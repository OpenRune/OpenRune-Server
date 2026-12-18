#!/usr/bin/env python3
"""Checks dependency declarations in the modules a pull request touches.

Reports five classes of mistake:

* a newly declared library the module never imports;
* a dependency whose types appear in the module's public ABI but is scoped
  ``implementation``/``compileOnly`` instead of ``api``, or the reverse;
* a ``compileOnly`` declaration, which this repository has no legitimate use for;
* a version pinned in a build script instead of ``gradle/libs.versions.toml``;
* a dependency that ``base-conventions``/``test-conventions`` already provides.

Only modules the pull request changed are inspected, matching how Spotless
ratchets formatting from the base branch.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
import tomllib
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path

BUILD_FILE = "build.gradle.kts"

# Scopes that put a dependency on a compile classpath, mapped to the source
# directories whose imports justify them. `runtimeOnly` is absent on purpose:
# a runtime dependency is never imported.
SCOPE_SOURCES = {
    "api": ("src/main",),
    "compileOnly": ("src/main",),
    "compileOnlyApi": ("src/main",),
    "implementation": ("src/main",),
    "testImplementation": ("src/test", "src/konsistTest"),
    "testCompileOnly": ("src/test", "src/konsistTest"),
    "integrationImplementation": ("src/integration",),
    "jmh": ("src/jmh",),
}

# Maven group ids are usually the package root. These are the ones that are not.
PACKAGE_OVERRIDES = {
    "apache-commons": ("org.apache.commons.codec",),
    "hikaricp": ("com.zaxxer.hikari",),
    "kotlin-inline-logger": ("com.github.michaelbull.logging",),
    "kotlin-coroutines-core": ("kotlinx.coroutines",),
    "kotlin-coroutines-test": ("kotlinx.coroutines",),
    "kotlinpoet": ("com.squareup.kotlinpoet",),
    # Jackson group ids are not package roots, and each artifact owns a distinct
    # subpackage. databind also re-exports core and annotations.
    "jackson-databind": (
        "com.fasterxml.jackson.databind",
        "com.fasterxml.jackson.core",
        "com.fasterxml.jackson.annotation",
    ),
    "jackson-module-kotlin": ("com.fasterxml.jackson.module.kotlin",),
    "jackson-dataformat-yaml": ("com.fasterxml.jackson.dataformat.yaml",),
    "jackson-dataformat-toml": ("com.fasterxml.jackson.dataformat.toml",),
    "konsist": ("com.lemonappdev.konsist",),
    "jupiter-api": ("org.junit.jupiter",),
    "jupiter-params": ("org.junit.jupiter",),
    "mockk": ("io.mockk",),
    "progressbar": ("me.tongfei.progressbar",),
    "guice": ("com.google.inject", "jakarta.inject", "javax.inject"),
    "embedded-postgres": ("io.zonky.test",),
    # The dev.or2 artifacts publish both namespaces.
    "or2-all-cache": ("dev.or2", "dev.openrune"),
    "or2-tools": ("dev.or2", "dev.openrune"),
    "or2-definition": ("dev.or2", "dev.openrune"),
    "or2-filesystem": ("dev.or2", "dev.openrune"),
    "or2-filestore": ("dev.or2", "dev.openrune"),
    "or2-server-utils": ("dev.or2", "dev.openrune"),
    "or2-wiki": ("dev.or2", "dev.openrune"),
    "or2-toml-rsconfig": ("dev.or2", "dev.openrune"),
    "openrune-central": ("dev.or2",),
    "openrune-central-common": ("dev.or2",),
    "openrune-central-worldlink": ("dev.or2",),
}

# `kotlin-reflect` shares the `kotlin.reflect` package with the stdlib, so an import
# cannot tell the two apart. Anything listed here is left to human review.
UNMAPPABLE = frozenset({"kotlin-reflect"})

# Provided to every module by build-logic, so a module must not declare them.
CONVENTION_PROVIDED = {
    "implementation(libs.guice)": "base-conventions already adds Guice to every module",
    "testImplementation(libs.mockk)": "test-conventions already adds MockK to every test source set",
    "implementation(projects.api.pluginCommons)": (
        "base-conventions already adds plugin-commons to every non-pack content module"
    ),
    "implementation(project(\":or-cache\"))": "base-conventions already adds or-cache to every module",
}

DECLARATION = re.compile(
    r"^\s*(?P<scope>[A-Za-z]+)\(\s*(?P<target>libs\.[A-Za-z0-9.]+|projects\.[A-Za-z0-9.]+)\s*\)\s*$"
)
IMPORT = re.compile(r"^import\s+([A-Za-z0-9_.]+)")
# A literal "group:artifact:version". Project paths (":or-cache"), plugin ids and coordinates
# whose version is interpolated from the catalog all have fewer than three literal parts.
HARDCODED_COORDINATE = re.compile(
    r"\"(?P<group>[A-Za-z][A-Za-z0-9_.-]*\.[A-Za-z0-9_.-]+|[A-Za-z][A-Za-z0-9_-]*)"
    r":(?P<artifact>[A-Za-z0-9_.-]+)"
    r":(?P<version>[0-9][A-Za-z0-9_.+-]*)\""
)
# explicitApi() forces explicit visibility and return types, so public ABI is greppable.
PUBLIC_DECL = re.compile(r"^\s*(?:@\w+(?:\([^)]*\))?\s+)*public\s")
ANNOTATION_ONLY = {"Inject", "Singleton", "Provides", "Named", "Nullable"}


@dataclass(frozen=True)
class Finding:
    file: str
    line: int
    message: str


def run_git(*args: str) -> str:
    result = subprocess.run(
        ("git", *args), capture_output=True, text=True, check=True, encoding="utf-8"
    )
    return result.stdout


def load_catalog(root: Path) -> dict[str, tuple[str, ...]]:
    """Maps each catalog alias to the package prefixes its artifact publishes."""
    with (root / "gradle" / "libs.versions.toml").open("rb") as file:
        libraries = tomllib.load(file).get("libraries", {})
    prefixes: dict[str, tuple[str, ...]] = {}
    for alias, entry in libraries.items():
        if alias in UNMAPPABLE:
            continue
        if alias in PACKAGE_OVERRIDES:
            prefixes[alias] = PACKAGE_OVERRIDES[alias]
            continue
        group = entry.get("group")
        if group is None and isinstance(entry.get("module"), str):
            group = entry["module"].split(":", 1)[0]
        if group:
            prefixes[alias] = (group,)
    return prefixes


def alias_of(target: str) -> str:
    """`libs.kotlin.inline.logger` -> `kotlin-inline-logger`."""
    return target.removeprefix("libs.").replace(".", "-")


def module_of(root: Path, path: str) -> str | None:
    current = Path(path).parent
    while True:
        if (root / current / BUILD_FILE).is_file():
            return current.as_posix()
        if current == Path("."):
            return None
        current = current.parent


def diff_spec(base: str, include_worktree: bool) -> list[str]:
    """Three-dot semantics, optionally extended to uncommitted work for local runs."""
    if include_worktree:
        return [run_git("merge-base", base, "HEAD").strip()]
    return [f"{base}...HEAD"]


def changed_modules(root: Path, spec: list[str]) -> set[str]:
    modules = set()
    for path in run_git("diff", "--name-only", *spec).splitlines():
        module = module_of(root, path)
        if module:
            modules.add(module)
    return modules


def added_declarations(spec: list[str]) -> list[tuple[str, int, str, str]]:
    """Returns (build file, line number, scope, target) for added dependency lines."""
    diff = run_git(
        "diff", "--unified=0", *spec, "--", f"*{BUILD_FILE}"
    ).splitlines()
    added: list[tuple[str, int, str, str]] = []
    path = ""
    line_no = 0
    for line in diff:
        if line.startswith("+++ b/"):
            path = line[6:]
        elif line.startswith("@@"):
            hunk = re.search(r"\+(\d+)", line)
            line_no = int(hunk.group(1)) if hunk else 0
        elif line.startswith("+") and not line.startswith("+++"):
            match = DECLARATION.match(line[1:])
            if match:
                added.append((path, line_no, match["scope"], match["target"]))
            line_no += 1
        elif not line.startswith("-"):
            line_no += 1
    return added


def is_kept(root: Path, path: str, line: int) -> bool:
    """True when a `// deps:keep` comment sits directly above the declaration.

    Needed because a dependency can be required on the compile classpath without ever
    being imported, e.g. when it supplies a supertype of a type the module does use.
    """
    build_file = root / path
    if not build_file.is_file():
        return False
    lines = build_file.read_text(encoding="utf-8").splitlines()
    index = line - 2
    while index >= 0:
        stripped = lines[index].strip()
        if not stripped.startswith("//"):
            return False
        if "deps:keep" in stripped:
            return True
        index -= 1
    return False


def imports_under(root: Path, module: str, subdirs: tuple[str, ...]) -> set[str]:
    found: set[str] = set()
    for subdir in subdirs:
        for source in (root / module / subdir).rglob("*.kt"):
            for line in source.read_text(encoding="utf-8", errors="replace").splitlines():
                match = IMPORT.match(line)
                if match:
                    found.add(match.group(1))
    return found


def uses_prefix(imports: set[str], prefixes: tuple[str, ...]) -> bool:
    return any(name.startswith(f"{prefix}.") for name in imports for prefix in prefixes)


def check_added(
    root: Path, spec: list[str], catalog: dict[str, tuple[str, ...]]
) -> list[Finding]:
    findings = []
    for path, line, scope, target in added_declarations(spec):
        if not target.startswith("libs.") or scope not in SCOPE_SOURCES:
            continue
        module = Path(path).parent.as_posix()
        prefixes = catalog.get(alias_of(target))
        if not prefixes:
            continue
        if is_kept(root, path, line):
            continue
        if not uses_prefix(imports_under(root, module, SCOPE_SOURCES[scope]), prefixes):
            findings.append(
                Finding(
                    path,
                    line,
                    f"{scope}({target}) is declared but `{module}` imports nothing from "
                    f"{'/'.join(prefixes)}. Remove it, or move it to runtimeOnly if it is only "
                    f"needed at runtime. If it supplies a supertype of a type used here, keep it "
                    f"and add a `// deps:keep <reason>` comment above the line.",
                )
            )
    return findings


def public_signatures(lines: list[str]) -> list[str]:
    """Each public declaration joined into one string, parameter lists included.

    Signatures routinely wrap across lines, so matching only the line carrying the
    `public` keyword misses types declared on continuation lines.
    """
    signatures = []
    index = 0
    while index < len(lines):
        if not PUBLIC_DECL.match(lines[index]):
            index += 1
            continue
        buffer = [lines[index]]
        depth = lines[index].count("(") - lines[index].count(")")
        cursor = index
        while depth > 0 and cursor + 1 < len(lines) and cursor - index < 40:
            cursor += 1
            buffer.append(lines[cursor])
            depth += lines[cursor].count("(") - lines[cursor].count(")")
        # A return type may sit on the line after the closing parenthesis.
        if cursor + 1 < len(lines) and buffer[-1].rstrip().endswith((":", ",")):
            cursor += 1
            buffer.append(lines[cursor])
        signatures.append(" ".join(buffer))
        index = cursor + 1
    return signatures


def public_abi_groups(root: Path, module: str) -> dict[str, set[str]]:
    """Maps package prefix -> type names that appear in the module's public signatures."""
    exposed: dict[str, set[str]] = defaultdict(set)
    for source in (root / module / "src/main").rglob("*.kt"):
        text = source.read_text(encoding="utf-8", errors="replace").splitlines()
        by_name: dict[str, str] = {}
        for line in text:
            match = IMPORT.match(line)
            if match:
                full = match.group(1)
                simple = full.rsplit(".", 1)[-1]
                if simple[:1].isupper():
                    by_name[simple] = full
        if not by_name:
            continue
        for signature in public_signatures(text):
            for simple, full in by_name.items():
                if simple in ANNOTATION_ONLY:
                    continue
                if re.search(rf"(?<![A-Za-z0-9_@]){re.escape(simple)}(?![A-Za-z0-9_])", signature):
                    exposed[full.rsplit(".", 1)[0]].add(simple)
    return exposed


def declarations_in(root: Path, module: str) -> list[tuple[int, str, str]]:
    build_file = root / module / BUILD_FILE
    found = []
    for number, line in enumerate(build_file.read_text(encoding="utf-8").splitlines(), 1):
        match = DECLARATION.match(line)
        if match:
            found.append((number, match["scope"], match["target"]))
    return found


def check_scopes(
    root: Path, modules: set[str], catalog: dict[str, tuple[str, ...]]
) -> list[Finding]:
    findings = []
    for module in sorted(modules):
        build_file = root / module / BUILD_FILE
        if not build_file.is_file() or not (root / module / "src/main").is_dir():
            continue
        source = build_file.read_text(encoding="utf-8")
        declarations = declarations_in(root, module)
        path = f"{module}/{BUILD_FILE}"

        for number, scope, target in declarations:
            if scope in ("compileOnly", "compileOnlyApi"):
                findings.append(
                    Finding(
                        path,
                        number,
                        f"{scope}({target}): this repository ships every dependency it compiles "
                        f"against. Use implementation (or api if it is in the public ABI), or "
                        f"runtimeOnly if it is only needed at runtime.",
                    )
                )

        # Without explicitApi() the sources do not spell `public`, so ABI cannot be read.
        if "explicitApi()" not in source:
            continue
        exposed = public_abi_groups(root, module)
        for number, scope, target in declarations:
            if not target.startswith("libs."):
                continue
            prefixes = catalog.get(alias_of(target))
            if not prefixes:
                continue
            leaked = {
                prefix: names
                for prefix, names in exposed.items()
                if any(prefix.startswith(p) for p in prefixes)
            }
            if scope == "implementation" and leaked:
                names = sorted({n for names in leaked.values() for n in names})
                findings.append(
                    Finding(
                        path,
                        number,
                        f"implementation({target}) leaks into the public ABI via "
                        f"{', '.join(names[:4])}. Consumers cannot name these types, so this "
                        f"must be api({target}).",
                    )
                )
            elif scope == "api" and not leaked:
                findings.append(
                    Finding(
                        path,
                        number,
                        f"api({target}) is not referenced by any public signature in `{module}`. "
                        f"Use implementation({target}) so it is not forced onto consumers.",
                    )
                )
    return findings


def check_catalog(root: Path, modules: set[str]) -> list[Finding]:
    """Every dependency version must come from gradle/libs.versions.toml."""
    findings = []
    for module in sorted(modules):
        build_file = root / module / BUILD_FILE
        if not build_file.is_file():
            continue
        path = f"{module}/{BUILD_FILE}"
        for number, line in enumerate(
            build_file.read_text(encoding="utf-8").splitlines(), 1
        ):
            match = HARDCODED_COORDINATE.search(line)
            if match is None or is_kept(root, path, number):
                continue
            alias = match["artifact"].replace(".", "-")
            findings.append(
                Finding(
                    path,
                    number,
                    f"`{match['group']}:{match['artifact']}:{match['version']}` pins a version in "
                    f"the build script. Add it to gradle/libs.versions.toml and reference it as "
                    f"libs.{alias.replace('-', '.')} so every module shares one version.",
                )
            )
    return findings


def check_convention_provided(root: Path, modules: set[str]) -> list[Finding]:
    findings = []
    for module in sorted(modules):
        build_file = root / module / BUILD_FILE
        if not build_file.is_file():
            continue
        is_content = module.startswith("content/") and not module.endswith("/pack")
        for number, line in enumerate(
            build_file.read_text(encoding="utf-8").splitlines(), 1
        ):
            stripped = line.strip()
            reason = CONVENTION_PROVIDED.get(stripped)
            if reason is None:
                continue
            if "pluginCommons" in stripped and not is_content:
                continue
            findings.append(
                Finding(f"{module}/{BUILD_FILE}", number, f"Remove `{stripped}`: {reason}.")
            )
    return findings


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="origin/main", help="ref to diff against")
    parser.add_argument("--report", type=Path, help="file to write the plain-text report to")
    parser.add_argument(
        "--include-worktree",
        action="store_true",
        help="also inspect uncommitted changes (for running locally before pushing)",
    )
    args = parser.parse_args()

    root = Path(run_git("rev-parse", "--show-toplevel").strip())
    catalog = load_catalog(root)
    spec = diff_spec(args.base, args.include_worktree)
    modules = changed_modules(root, spec)

    findings = [
        *check_added(root, spec, catalog),
        *check_scopes(root, modules, catalog),
        *check_catalog(root, modules),
        *check_convention_provided(root, modules),
    ]
    findings = sorted(set(findings), key=lambda f: (f.file, f.line))

    for finding in findings:
        print(f"::error file={finding.file},line={finding.line}::{finding.message}")
    if args.report:
        lines = [f"{f.file}:{f.line}  {f.message}" for f in findings]
        args.report.write_text("\n".join(lines) + ("\n" if lines else ""), encoding="utf-8")
    if not findings:
        print(f"No dependency issues in {len(modules)} changed module(s).")
    return 1 if findings else 0


if __name__ == "__main__":
    sys.exit(main())

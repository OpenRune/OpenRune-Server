#!/usr/bin/env python3
"""Fail when a change adds db tables with the old Kotlin DSL, and write converted TOML.

Only files changed against --base are inspected, and only tables that the change
adds. Existing tables already on the base branch are left alone. The packer reads
TOML from pack/src/main/resources/pack/dbtables/. This check does not need a cache
build.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

ALLOWED = {
    "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionTable.kt",
    "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionRowBuilder.kt",
    "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionColumns.kt",
    "or-cache/src/main/kotlin/dev/openrune/tables/production/ProductionSerializer.kt",
}
SKIP_DIRS = {".git", ".gradle", "build", "out", ".idea", "node_modules"}
DSL = re.compile(r"\b(?:dbTable|productionTable)\s*\(")
PACKED = re.compile(r"override\s+fun\s+dbTables\s*\(")
TABLE = re.compile(r'dbTable\(\s*"dbtable\.([A-Za-z0-9_]+)"([^)]*)\)')
PRODUCTION = re.compile(r'productionTable\(\s*"dbtable\.([A-Za-z0-9_]+)"([^)]*)\)')
CONST = re.compile(r"const val ([A-Z0-9_]+)\s*=\s*(\d+)")
COLUMN = re.compile(r'column\(\s*"([^"]+)"\s*,\s*([A-Za-z0-9_]+)\s*,\s*([^)]+)\)')
TYPE = re.compile(r"VarType\.([A-Z0-9_]+)")
ROW = re.compile(r'row\(\s*"((?:dbrow\.)?[A-Za-z0-9_]+)"')
LOOP = re.compile(r"for\s*\(\s*(\w+)\s+in\s+(\w+)\s*\)")
STRING = re.compile(r'"([^"]+)"')
MAPPING_LIST = re.compile(
    r"listOf\(([\s\S]*?)\)\s*\.map\s*\{\s*ConstantProvider\.getMapping"
)
PRODUCTION_CALL = re.compile(r"production\s*\{([\s\S]*?)\}")
PRODUCTION_FIELD = re.compile(r"(input|statReq|xp|output|category)\s*=\s*([^\n]+)")


@dataclass
class Converted:
    table: str
    toml: str
    source: Path


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=".")
    parser.add_argument("--report", required=True)
    parser.add_argument("--base", default="origin/main", help="ref to diff against")
    args = parser.parse_args()

    root = Path(args.root).resolve()
    report_dir = Path(args.report)
    converted_dir = report_dir / "converted"
    report_dir.mkdir(parents=True, exist_ok=True)
    if converted_dir.exists():
        for child in converted_dir.glob("*"):
            child.unlink()
    converted_dir.mkdir(parents=True, exist_ok=True)

    sources = dsl_sources(root, args.base)
    converted: list[Converted] = []
    for source in sources:
        converted.extend(new_tables(root, source, args.base))

    for item in converted:
        (converted_dir / f"{item.table}.toml").write_text(item.toml, encoding="utf-8")

    report = build_report(root, sources, converted)
    (report_dir / "report.txt").write_text(report, encoding="utf-8")
    sys.stdout.write(report)
    return 1 if sources else 0


def dsl_sources(root: Path, base: str) -> list[Path]:
    hits: list[Path] = []
    for relative in changed_kotlin(root, base):
        if relative in ALLOWED:
            continue
        if "/src/test/" in f"/{relative}" or "/src/integration/" in f"/{relative}":
            continue
        path = root / relative
        if not path.is_file():
            continue
        if new_tables(root, path, base) or new_packed_override(root, path, base):
            hits.append(path)
    return hits


def new_tables(root: Path, path: Path, base: str) -> list[Converted]:
    relative = path.relative_to(root).as_posix()
    current = path.read_text(encoding="utf-8")
    previous = base_text(root, base, relative)
    added = table_names(current) - table_names(previous)
    if not added and not (DSL.search(current) and not table_names(previous) and path_is_new(root, base, relative)):
        return []
    converted = [item for item in convert_file(path) if item.table in added or not table_names(previous)]
    if converted:
        return converted
    if added:
        return [Converted(name, "", path) for name in sorted(added)]
    return []


def new_packed_override(root: Path, path: Path, base: str) -> bool:
    relative = path.relative_to(root).as_posix()
    current = path.read_text(encoding="utf-8")
    if not packed_override(current):
        return False
    return not packed_override(base_text(root, base, relative))


def table_names(text: str) -> set[str]:
    return {match.group(1) for match in TABLE.finditer(text)} | {
        match.group(1) for match in PRODUCTION.finditer(text)
    }


def changed_kotlin(root: Path, base: str) -> list[str]:
    names: set[str] = set()
    merge = (run_git(root, "merge-base", base, "HEAD") or "").strip()
    if merge:
        names.update(run_git(root, "diff", "--name-only", "--diff-filter=ACMR", merge, "HEAD", "--", "*.kt").splitlines())
    names.update(run_git(root, "diff", "--name-only", "--diff-filter=ACMR", "HEAD", "--", "*.kt").splitlines())
    names.update(run_git(root, "ls-files", "--others", "--exclude-standard", "--", "*.kt").splitlines())
    return sorted(name.replace("\\", "/") for name in names if name.endswith(".kt"))


def base_text(root: Path, base: str, relative: str) -> str:
    merge = (run_git(root, "merge-base", base, "HEAD") or "").strip() or base
    shown = run_git(root, "show", f"{merge}:{relative}", check=False)
    return shown if shown is not None else ""


def path_is_new(root: Path, base: str, relative: str) -> bool:
    return base_text(root, base, relative) == ""


def run_git(root: Path, *args: str, check: bool = True) -> str | None:
    result = subprocess.run(
        ["git", *args],
        cwd=root,
        capture_output=True,
        text=True,
        check=False,
    )
    if result.returncode != 0:
        if check:
            return ""
        return None
    return result.stdout


def packed_override(text: str) -> bool:
    match = PACKED.search(text)
    if not match:
        return False
    return "emptyList()" not in text[match.end() : match.end() + 240]


def convert_file(path: Path) -> list[Converted]:
    text = path.read_text(encoding="utf-8")
    constants = {name: int(value) for name, value in CONST.findall(text)}
    converted: list[Converted] = []
    for match in TABLE.finditer(text):
        body = block_body(text, match.end() - 1)
        if body is None:
            continue
        converted.append(
            Converted(
                match.group(1),
                render_table(match.group(1), "serverOnly = true" in match.group(2), body, constants, text),
                path,
            )
        )
    for match in PRODUCTION.finditer(text):
        body = block_body(text, match.end() - 1)
        if body is None:
            continue
        converted.append(
            Converted(
                match.group(1),
                render_production(match.group(1), "serverOnly = true" in match.group(2), body, constants),
                path,
            )
        )
    return converted


def render_table(
    table: str,
    server_only: bool,
    body: str,
    constants: dict[str, int],
    file_text: str,
) -> str:
    columns: dict[int, tuple[str, list[str]]] = {}
    for match in COLUMN.finditer(body):
        column_id = resolve_id(match.group(2), constants)
        types = TYPE.findall(match.group(3))
        if column_id is None or not types:
            continue
        columns[column_id] = (match.group(1), types)

    lines = [f"[[dbtable.{table}]]"]
    if server_only:
        lines.append("isServerOnly = true")
    lines += ["", "[columns]"]
    for column_id in sorted(columns):
        name, types = columns[column_id]
        lines.append(f"{name} = {encode_types(types)}")
    lines.append("")

    for match in ROW.finditer(body):
        row_body = block_body(body, match.end() - 1)
        if row_body is None:
            continue
        lines.extend(render_row(match.group(1).split(".")[-1], row_body, columns, constants))

    for match in LOOP.finditer(body):
        loop_body = block_body(body, match.end() - 1)
        if loop_body is None:
            continue
        for row_name, row_body in expand_loop(file_text, match.group(2), match.group(1), loop_body):
            lines.extend(render_row(row_name, row_body, columns, constants))

    return "\n".join(lines).rstrip() + "\n"


def render_production(table: str, server_only: bool, body: str, constants: dict[str, int]) -> str:
    lines = [f"[[dbtable.{table}]]"]
    if server_only:
        lines.append("isServerOnly = true")
    lines += ['serializer = "production"', ""]
    for match in ROW.finditer(body):
        row_body = block_body(body, match.end() - 1)
        if row_body is None:
            continue
        lines.append(f"[[dbrow.{match.group(1).split('.')[-1]}]]")
        for call in PRODUCTION_CALL.finditer(row_body):
            for field in PRODUCTION_FIELD.finditer(call.group(1)):
                lines.append(f"{field.group(1)} = {field.group(2).strip().rstrip(',')}")
        for column_id, raw in column_sets(row_body):
            resolved = resolve_id(column_id, constants)
            if resolved is None:
                continue
            lines.append(f"col_{resolved} = {toml_value(raw)}")
        lines.append("")
    return "\n".join(lines).rstrip() + "\n"


def render_row(
    row_name: str,
    row_body: str,
    columns: dict[int, tuple[str, list[str]]],
    constants: dict[str, int],
) -> list[str]:
    lines = [f"[[dbrow.{row_name}]]"]
    for column_id, raw in column_sets(row_body):
        resolved = resolve_id(column_id, constants)
        if resolved is None or resolved not in columns:
            continue
        name, types = columns[resolved]
        lines.append(f"{name} = {toml_value(raw, types)}")
    lines.append("")
    return lines


def expand_loop(file_text: str, list_name: str, item: str, loop_body: str) -> list[tuple[str, str]]:
    match = re.search(rf"(?:val|var)\s+{list_name}\s*=\s*listOf\(([\s\S]*?)\)\s*(?:\n|$)", file_text)
    if not match:
        return []
    fields = row_fields(file_text)
    rows: list[tuple[str, str]] = []
    for ctor in re.finditer(r"\w+\(([\s\S]*?)\)", match.group(1)):
        args = split_args(ctor.group(1))
        if not fields or len(args) < len(fields):
            continue
        values = dict(zip(fields, args))
        row_name = values.get("row", "").strip('"').split(".")[-1]
        if not row_name:
            continue
        expanded = loop_body
        for field, value in values.items():
            expanded = expanded.replace(f"{item}.{field}", value)
        rows.append((row_name, expanded))
    return rows


def row_fields(file_text: str) -> list[str]:
    match = re.search(r"data class \w+\(([\s\S]*?)\)", file_text)
    if not match:
        return []
    fields = []
    for part in match.group(1).split(","):
        found = re.search(r"(?:val|var)\s+(\w+)", part)
        if found:
            fields.append(found.group(1))
    return fields


def column_sets(body: str) -> list[tuple[str, str]]:
    sets: list[tuple[str, str]] = []
    for match in re.finditer(r"column(?:RSCM)?\(", body):
        open_at = match.end() - 1
        close_at = matching_paren(body, open_at)
        if close_at is None:
            continue
        args = split_args(body[open_at + 1 : close_at])
        if len(args) >= 2:
            sets.append((args[0], ", ".join(args[1:])))
    return sets


def toml_value(raw: str, types: list[str] | None = None) -> str:
    text = raw.strip().rstrip(",")
    mapped = MAPPING_LIST.search(text)
    if mapped:
        return format_list([f'"{symbol}"' for symbol in STRING.findall(mapped.group(1))])
    if text.startswith("listOf(") and text.endswith(")"):
        return format_list([toml_value(item, types) for item in split_args(text[7:-1])])
    if text in {"true", "false"}:
        return text
    if text.startswith('"') and text.endswith('"'):
        return text
    if types == ["BOOLEAN"]:
        return "true" if text in {"1", "true"} else "false"
    return text


def encode_types(types: list[str]) -> str:
    if len(types) == 1:
        return f'"{types[0]}"'
    if len(set(types)) == 1:
        return f'{{ type = "{types[0]}", count = {len(types)} }}'
    return "[" + ", ".join(f'"{item}"' for item in types) + "]"


def format_list(values: list[str]) -> str:
    if len(values) <= 2:
        return "[" + ", ".join(values) + "]"
    inner = ",\n    ".join(values)
    return "[\n    " + inner + ",\n]"


def resolve_id(token: str, constants: dict[str, int]) -> int | None:
    if token.isdigit():
        return int(token)
    return constants.get(token)


def block_body(text: str, start_at: int) -> str | None:
    start = text.find("{", start_at)
    if start < 0:
        return None
    depth = 0
    for index in range(start, len(text)):
        if text[index] == "{":
            depth += 1
        elif text[index] == "}":
            depth -= 1
            if depth == 0:
                return text[start + 1 : index]
    return None


def matching_paren(text: str, open_at: int) -> int | None:
    depth = 0
    quote = False
    for index in range(open_at, len(text)):
        char = text[index]
        if char == '"' and (index == 0 or text[index - 1] != "\\"):
            quote = not quote
        elif not quote and char == "(":
            depth += 1
        elif not quote and char == ")":
            depth -= 1
            if depth == 0:
                return index
    return None


def split_args(text: str) -> list[str]:
    args: list[str] = []
    current: list[str] = []
    depth = 0
    quote = False
    for char in text:
        if char == '"':
            quote = not quote
            current.append(char)
        elif not quote and char in "([{":
            depth += 1
            current.append(char)
        elif not quote and char in ")]}":
            depth -= 1
            current.append(char)
        elif not quote and char == "," and depth == 0:
            args.append("".join(current).strip())
            current = []
        else:
            current.append(char)
    if current:
        args.append("".join(current).strip())
    return [arg for arg in args if arg]


def suggested_path(root: Path, item: Converted) -> str:
    relative = item.source.relative_to(root).as_posix()
    pack = re.search(r"(.*/pack)/src/main/kotlin/", relative)
    if pack:
        return f"{pack.group(1)}/src/main/resources/pack/dbtables/{item.table}.toml"
    module = re.search(r"(.*/content/.+?)/src/main/", relative)
    if module:
        return f"{module.group(1)}/pack/src/main/resources/pack/dbtables/{item.table}.toml"
    return f"pack/src/main/resources/pack/dbtables/{item.table}.toml"


def build_report(root: Path, sources: list[Path], converted: list[Converted]) -> str:
    if not sources:
        return "No new db tables use the old Kotlin DSL.\n"
    lines = [
        "New db tables must use the TOML format, not the old Kotlin DSL.",
        "",
        "Write one table per file under pack/src/main/resources/pack/dbtables/.",
        "Leave PluginPack.dbTables() empty; the packer loads that directory automatically.",
        "Use RSCM symbols rather than raw ids, and put defaults on the column.",
        "",
        "Changed files that add Kotlin DSL tables:",
    ]
    for source in sources:
        lines.append(f"- {source.relative_to(root).as_posix()}")
    lines.append("")
    if converted:
        lines.append("Converted TOML:")
        seen: set[str] = set()
        for item in converted:
            if item.table in seen:
                continue
            seen.add(item.table)
            lines += [
                "",
                f"## {item.table}.toml",
                f"Put this at {suggested_path(root, item)}",
                "",
                "```toml",
                item.toml.rstrip() if item.toml else "# Conversion needs a manual rewrite of this table.",
                "```",
            ]
        lines += ["", "The same files are in the dbtable-format artifact."]
    else:
        lines.append("The old DSL could not be converted automatically. Rewrite each new table as TOML.")
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    sys.exit(main())

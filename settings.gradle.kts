// build-logic is loaded here, above all projects. Loaded per project, the Kotlin plugin sits below
// the type-safe accessors generated from the module list and the version catalog. Each new module
// or library then changes its classloader, and with it the cache key of every Kotlin compilation.
pluginManagement {
    includeBuild("build-logic")
}

rootProject.name = "OpenRune-Server"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

plugins {
    id("build-logic-classpath")
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val centralServerBuild = providers.gradleProperty("openrune.central.includeBuild")
if (centralServerBuild.isPresent) {
    includeBuild(centralServerBuild.get())
}

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        mavenLocal()
        maven("https://jitpack.io")
        maven("https://repo.openrs2.org/repository/openrs2") {
            content { includeGroup("org.openrs2") }
        }
        maven("https://repo.openrs2.org/repository/openrs2-snapshots") {
            content { includeGroup("org.openrs2") }
        }
        maven("https://raw.githubusercontent.com/OpenRune/hosting/master")
    }
}

include(
    "api",
    "content",
    "engine",
    "server",
    "or-cache",
    "example-plugin",
    "tools:osrs-mcp",
    "tools:wiki-dumping",
)

// Collected here so :or-cache can depend on every content pack without reaching into
// `project(":content").subprojects`, which configures all 199 content projects eagerly.
val contentPackProjects = mutableListOf<String>()

includeProjects(project(":api"))
includeProjects(project(":content"))
includeProjects(project(":engine"))
includeProjects(project(":server"))

gradle.extra["contentPackProjects"] = contentPackProjects.toList()

// The configuration cache does not see a plain directory walk, so it would keep reusing an entry
// that misses a new module. It does re-evaluate a ValueSource on every build.
abstract class ModulePaths : ValueSource<List<String>, ModulePaths.Parameters> {
    interface Parameters : ValueSourceParameters {
        val root: DirectoryProperty
    }

    override fun obtain(): List<String> {
        val root = parameters.root.get().asFile
        return root
            .walk()
            .onEnter { it.name != "build" && it.name != "src" }
            .filter { it != root && it.resolve("build.gradle.kts").exists() }
            .map { it.relativeTo(root).invariantSeparatorsPath.replace('/', ':') }
            .toList()
    }
}

fun includeProjects(pluginProject: ProjectDescriptor) {
    providers
        .of(ModulePaths::class) { parameters.root.set(pluginProject.projectDir) }
        .get()
        .forEach { includeModule("${pluginProject.name}:$it") }
}

fun includeModule(projectPath: String) {
    include(projectPath)

    // Plugin packs all live in a directory named `pack`, so they would share `org.rsmod:pack`
    // coordinates and Gradle would drop all but one by conflict resolution. Naming them after the
    // plugin keeps the directory convention and makes the coordinates distinct.
    val project = project(":$projectPath")
    if (project.name == "pack") {
        project.name = "${project.parent?.name}-pack"
        contentPackProjects += project.path
    }
}

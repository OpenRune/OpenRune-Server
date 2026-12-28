import java.nio.file.Files
import java.nio.file.Path

rootProject.name = "OpenRune-Server"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val centralServerBuild = providers.gradleProperty("openrune.central.includeBuild")
if (centralServerBuild.isPresent) {
    includeBuild(centralServerBuild.get())
}

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    includeBuild("build-logic")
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

fun includeProjects(pluginProject: ProjectDescriptor) {
    val projectPath = pluginProject.projectDir.toPath()
    pluginProject.projectDir
        .walk()
        .onEnter { it.name != "build" && it.name != "src" }
        .filter(File::isDirectory)
        .forEach { searchProject(pluginProject.name, projectPath, it.toPath()) }
}

fun searchProject(parentName: String, root: Path, currentPath: Path) {
    val hasBuildFile = Files.exists(currentPath.resolve("build.gradle.kts"))
    if (!hasBuildFile) {
        return
    }
    val relativePath = root.relativize(currentPath)
    if (relativePath.toString().isEmpty()) {
        return
    }
    val projectName = relativePath.toString().replace(File.separator, ":")
    val projectPath = "$parentName:$projectName"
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

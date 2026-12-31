plugins {
    id("base-conventions")
}

// Only dedicated `pack` submodules are on the cache-build classpath. A content plugin keeps its
// cache data (db tables, configs, models, sprites) in a `<plugin>/pack` module so building the
// cache never has to compile the plugin's game scripts or their api/content dependencies.
// settings.gradle.kts collects the list while it walks the tree, so this never has to reach into
// `project(":content").subprojects` and configure all 199 content projects.
@Suppress("UNCHECKED_CAST")
val contentPackProjects = gradle.extra["contentPackProjects"] as List<String>

dependencies {
    implementation(libs.kotlin.coroutines.core)

    implementation(rootProject.libs.or2.all.cache)
    implementation(rootProject.project.libs.or2.tools)
    implementation(rootProject.project.libs.or2.server.utils)
    api(libs.or2.definition)
    api(libs.or2.filestore)
    api(libs.or2.filesystem)

    contentPackProjects.forEach { runtimeOnly(project(it)) }
    implementation(projects.engine.map)
    implementation(projects.engine.routefinder)
    implementation(libs.kotlin.inline.logger)
    implementation(libs.kotlinpoet)
    implementation(libs.progressbar)
    implementation(libs.netty.buffer)
    implementation(libs.jackson.dataformat.toml)
    implementation(libs.jackson.databind)
    implementation(libs.or2.toml.rsconfig)
    implementation(libs.logback.classic)
    implementation(libs.fastutil)
    implementation(libs.classgraph)
}

tasks {
    register<JavaExec>("checkDbTables") {
        group = "cache"
        description = "Validate packed db table TOML without building the cache"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("CHECK_DBTABLES")
        dependsOn("classes")
    }

    register<JavaExec>("checkDbTableFormat") {
        group = "cache"
        description = "Fail when a change adds db tables with the old Kotlin DSL, and write converted TOML"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("CHECK_DBTABLE_FORMAT", providers.gradleProperty("dbTableFormatBase").orElse("origin/main").get())
        dependsOn("classes")
    }

    register("buildCache",JavaExec::class) {
        group = "cache"
        description = "Build Cache"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("BUILD")
    }

    register("freshCache",JavaExec::class) {
        group = "cache"
        description = "Fresh Install Cache"

        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("FRESH_INSTALL")
    }

    register<JavaExec>("exportBaseGamevals") {
        group = "cache"
        description = "Download the OSRS cache and export only its revision-specific gameval symbols"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("EXPORT_BASE_GAMEVALS")
    }

    register("cleanCs2", JavaExec::class) {
        group = "tools"
        description = "Deletes the generated CS2 directory from user app data."

        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("CLEAN_CS2")
    }

    register<JavaExec>("downloadTransports") {
        group = "cache"
        description = "Updates the bundled Shortest Path TSVs using the current revision's gamevals"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = buildList {
            add("DOWNLOAD_TRANSPORTS")
            providers.gradleProperty("baseGamevalsDir").orNull?.let {
                add(rootProject.file(it).absolutePath)
            }
        }
    }

    register<JavaExec>("dumpLocs") {
        group = "tools"
        description = "Prints every placement of the locs in -Plocs (symbols, ids or x1:z1:x2:z2)"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("DUMP_LOCS", (project.findProperty("locs") ?: "").toString())
    }

    register<JavaExec>("dumpSeqs") {
        group = "tools"
        description = "Prints how many ticks the animations in -Pseqs run for"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = listOf("DUMP_SEQS", (project.findProperty("seqs") ?: "").toString())
    }

    register<JavaExec>("checkGamevals") {
        group = "tools"
        description =
            "Reports every \"table.name\" gameval referenced in source or TOML that no gamevals table " +
                "defines (-PfailOnMissing exits non-zero for CI)"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = buildList {
            add("CHECK_GAMEVALS")
            if (project.hasProperty("failOnMissing")) add("--fail")
            providers.gradleProperty("baseGamevalsDir").orNull?.let {
                add("--snapshot-dir=${rootProject.file(it).absolutePath}")
            }
        }
    }

    register<JavaExec>("freeGamevals") {
        group = "tools"
        description =
            "Prints -Pcount free ids for the gameval table in -Ptable (-Pconsecutive for one block), " +
                "or how many ids every table has left"
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.CacheToolsKt")
        args = buildList {
            add("FREE_GAMEVALS")
            add(providers.gradleProperty("table").getOrElse(""))
            add(providers.gradleProperty("count").getOrElse("1"))
            if (project.hasProperty("consecutive")) add("--consecutive")
        }
    }

    register<JavaExec>("mergePluginGamevals") {
        group = "cache"
        description =
            "Writes plugin gamevals.toml entries into .data/gamevals/*.rscm (used by release CI)"

        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("dev.openrune.gamevals.PluginGamevalMergerKt")
        workingDir = rootProject.projectDir
        dependsOn("classes")
    }



}

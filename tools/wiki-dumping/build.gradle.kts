plugins {
    id("base-conventions")
}

dependencies {
    implementation(projects.orCache)
    implementation(projects.engine.map)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.parsers.json)
    implementation(projects.api.parsers.toml)
    implementation(libs.jackson.dataformat.toml)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.or2.all.cache)
    implementation(libs.or2.toml.rsconfig)
    implementation(libs.or2.wiki)
    implementation(libs.ktor.client.cio)
    implementation(libs.kotlin.coroutines.core)
}

tasks.register<JavaExec>("reformatDropTables") {
    group = "application"
    description = "Reformat drop table TOML files under content/drops resources."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.rsmod.tools.wiki.dumping.DropTableTomlReformatterKt")
    args(rootProject.file("content/drops/src/main/resources/drops/tables").absolutePath)
}

tasks.register<JavaExec>("dumpNpcDrops") {
    group = "application"
    description =
        "Runs NpcDropTableWikiDumper. Example: " +
            "./gradlew :tools:wiki-dumping:dumpNpcDrops --args=\"Black Knight --json --quiet\""
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.rsmod.tools.wiki.dumping.NpcDropTableWikiDumperKt")
}

tasks.register<JavaExec>("dumpNpcSpawns") {
    group = "application"
    description =
        "Dumps 2021-spawns.csv to .data/raw-cache/map/npcs TOML files (area-bucketed) " +
            "and npc_radius.txt. Example: ./gradlew :tools:wiki-dumping:dumpNpcSpawns --args=\"--quiet\""
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.rsmod.tools.wiki.dumping.NpcSpawnCsvDumperKt")
}

tasks.register<JavaExec>("fillUnknownDropRates") {
    group = "application"
    description =
        "Fills 'Unknown wiki drop rate' markers in drop tables from the wiki Dropsline Bucket API"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.rsmod.tools.wiki.dumping.dropfill.UnknownDropRateFillerKt")
    args("--root=${rootProject.projectDir.absolutePath}")
}

tasks.register<JavaExec>("dumpShops") {
    group = "application"
    description =
        "Dumps wiki shop stock to .data/raw-cache/server/shops TOML files. " +
            "Example: ./gradlew :tools:wiki-dumping:dumpShops --args=\"--inv=axeshop --quiet\""
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.rsmod.tools.wiki.dumping.ShopWikiDumperKt")
}

tasks.register<JavaExec>("dumpNpcCombatStats") {
    group = "application"
    description =
        "Writes the npc combat stats, respawn times and aggression the client cache lacks to " +
            ".data/raw-cache/server/npc_combat_stats.toml, from the wiki's monster infoboxes"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.rsmod.tools.wiki.dumping.NpcCombatStatsDumperKt")
    // or-cache reads the revision from ../game.yml.
    workingDir = rootProject.file("or-cache")
}

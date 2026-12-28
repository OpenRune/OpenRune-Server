plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.jackson.databind)
    implementation(libs.openrune.central.common)
    implementation(libs.kotlin.inline.logger)
    runtimeOnly(libs.logback.classic)
    implementation(projects.api.db)
    implementation(projects.api.serverConfig)
    implementation(projects.api.gameProcess)
    implementation(projects.api.parsers.json)
    implementation(projects.api.realm)
    implementation(projects.api.script)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.plugin)
    implementation(projects.server.services)
}

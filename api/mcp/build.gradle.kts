plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    api(projects.engine.plugin)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.kotlin.inline.logger)
    implementation(projects.api.gameProcess)
    implementation(projects.api.script)
    implementation(projects.api.serverConfig)
    implementation(projects.engine.events)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.server.services)
}

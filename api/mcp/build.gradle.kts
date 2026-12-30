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
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.repo)
    implementation(projects.api.script)
    implementation(projects.api.serverConfig)
    implementation(projects.engine.events)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.objtx)
    implementation(projects.engine.routefinder)
    implementation(projects.server.services)
    implementation(projects.tools.osrsMcp)
    implementation(libs.kotlin.coroutines.core)
}

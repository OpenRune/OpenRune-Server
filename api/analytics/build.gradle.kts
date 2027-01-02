plugins {
    id("base-conventions")
}

dependencies {
    implementation(libs.jackson.databind)
    implementation(libs.kotlin.inline.logger)
    runtimeOnly(libs.logback.classic)
    implementation(projects.api.areaChecker)
    implementation(projects.api.cache)
    implementation(projects.api.generated)
    implementation(projects.api.death)
    implementation(projects.api.gameProcess)
    api(projects.api.invStorage)
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.registry)
    implementation(projects.api.repo)
    implementation(projects.api.script)
    implementation(projects.api.serverConfig)
    implementation(projects.api.shops)
    implementation(projects.engine.events)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.plugin)
    testImplementation(libs.jupiter.api)
}

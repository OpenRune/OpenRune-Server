plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.jackson.databind)
    api(libs.openrune.central.common)
    implementation(projects.api.attr)
    implementation(libs.kotlin.inline.logger)
    runtimeOnly(libs.logback.classic)
    implementation(libs.kotlin.coroutines.core)
    implementation(projects.api.db)
    implementation(projects.api.parsers.jackson)
    implementation(projects.api.parsers.json)
    implementation(projects.api.serverConfig)
    api(projects.engine.game)
    testImplementation(projects.api.invtx)
    implementation(projects.engine.map)
    implementation(projects.engine.module)
    implementation(projects.server.services)
}

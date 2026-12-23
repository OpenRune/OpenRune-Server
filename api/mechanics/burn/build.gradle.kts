plugins {
    id("base-conventions")
    id("integration-test-suite")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.api.npc)
    implementation(projects.api.player)
    implementation(projects.api.script)
    implementation(projects.engine.game)
    implementation(projects.engine.plugin)
    integrationImplementation(projects.api.gameProcess)
}

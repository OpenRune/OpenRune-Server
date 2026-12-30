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
    implementation(projects.api.playerOutput)
    implementation(projects.api.script)
    implementation(projects.api.utils.utilsMap)
    implementation(projects.engine.game)
    implementation(projects.engine.plugin)
    integrationImplementation(projects.api.gameProcess)
}

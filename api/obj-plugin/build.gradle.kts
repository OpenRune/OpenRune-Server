plugins {
    id("base-conventions")
    id("integration-test-suite")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.repo)
    implementation(projects.api.script)
    implementation(projects.api.scriptAdvanced)
    implementation(projects.engine.coroutine)
    implementation(projects.engine.events)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.objtx)
    implementation(projects.engine.plugin)
}

dependencies {
    integrationImplementation(libs.guice)
    integrationImplementation(libs.rsprot.api)
    integrationImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.invtx)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.api.repo)
    integrationImplementation(projects.engine.game)
    integrationImplementation(projects.engine.map)
}

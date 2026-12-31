plugins {
    id("base-conventions")
    id("integration-test-suite")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.fastutil)
    implementation(projects.api.cache)
    implementation(projects.api.config)
    implementation(projects.api.invStorage)
    implementation(projects.api.playerOutput)
    implementation(projects.api.repo)
    implementation(projects.engine.events)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.objtx)
    implementation(projects.engine.plugin)

}

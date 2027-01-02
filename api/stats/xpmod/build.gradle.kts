plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.engine.game)
    implementation(projects.engine.module)
    integrationImplementation(projects.api.invtx)
}

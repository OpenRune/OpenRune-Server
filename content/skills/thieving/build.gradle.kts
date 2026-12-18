plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    integrationImplementation(projects.api.pluginCommons)
}

plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.bosses)
    implementation(projects.content.areas.wilderness)
    integrationImplementation(projects.api.pluginCommons)
    integrationImplementation(projects.api.bosses)
    integrationImplementation(projects.api.hitPlugin)
}

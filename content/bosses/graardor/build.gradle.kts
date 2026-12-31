plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.bosses)
    implementation(projects.api.instances)
    implementation(projects.content.areas.godwars)
    integrationImplementation(projects.api.instances)
    integrationImplementation(projects.api.player)
    integrationImplementation(projects.content.areas.godwars)
    integrationImplementation(projects.engine.coroutine)
}

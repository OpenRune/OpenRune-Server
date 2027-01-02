plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.instances)
    implementation(projects.api.registry)
    implementation(projects.content.events.shootingStars)
    implementation(projects.content.quest)
    integrationImplementation(projects.api.attr)
    integrationImplementation(projects.api.instances)
    integrationImplementation(projects.engine.coroutine)
}

plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.generated)
    integrationImplementation(projects.api.pluginCommons)
    integrationImplementation(projects.api.deathPlugin)
    integrationImplementation(projects.content.raids.toa)
}

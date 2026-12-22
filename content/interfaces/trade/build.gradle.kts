plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.scriptAdvanced)

    integrationImplementation(projects.api.net)
}

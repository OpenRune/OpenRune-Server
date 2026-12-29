plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.account)
    implementation(projects.api.scriptAdvanced)

    integrationImplementation(projects.api.account)
    integrationImplementation(projects.api.net)
}

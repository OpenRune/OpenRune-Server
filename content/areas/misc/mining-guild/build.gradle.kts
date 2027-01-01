plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.interfaces.bank)
    integrationImplementation(projects.api.net)
}

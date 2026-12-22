plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.skills.herblore)
    integrationImplementation(projects.api.hitPlugin)
    integrationImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.invtx)
    integrationImplementation(projects.content.skills.herblore)
}

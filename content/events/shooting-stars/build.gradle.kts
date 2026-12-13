plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.pluginCommons)
    implementation(projects.api.attr)
    implementation(projects.api.shops)
    implementation(projects.content.skills.mining)
    implementation(projects.content.skills.utils)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.dataformat.toml)
    implementation(libs.jackson.module.kotlin)

    integrationImplementation(projects.api.pluginCommons)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.content.areas.wilderness)
    integrationImplementation(libs.mockk)
    integrationImplementation(libs.rsprot.api)
}

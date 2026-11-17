plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.objCharges)
    implementation(projects.api.player)
    implementation(projects.api.pluginCommons)
    implementation(projects.api.registry)
    implementation(projects.content.skills.utils)
    testImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.invtx)
    integrationImplementation(projects.api.invStorage)
    testImplementation(libs.rsprot.api)
    testImplementation(projects.api.objCharges)
}

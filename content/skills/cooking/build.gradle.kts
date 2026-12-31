plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.registry)
    implementation(projects.content.skills.utils)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.quest)
    testImplementation(projects.api.invStorage)
    testImplementation(libs.rsprot.api)
    integrationImplementation(libs.fastutil)
    integrationImplementation(projects.api.account)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.content.interfaces.settings)
    integrationImplementation(projects.content.skills.utils)
}

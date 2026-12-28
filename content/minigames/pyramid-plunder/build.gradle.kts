plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.other.pets)
    implementation(projects.content.quest)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.api.registry)
    integrationImplementation(libs.rsprot.api)
}

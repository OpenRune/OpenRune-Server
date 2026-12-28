plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.content.drops)
    implementation(projects.content.other.pets)
    implementation(projects.content.quest)
    implementation(projects.engine.utilsBits)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.api.hitPlugin)
    integrationImplementation(projects.api.registry)
    integrationImplementation(projects.content.drops)
    integrationImplementation(projects.engine.coroutine)
    integrationImplementation(projects.engine.utilsBits)
    integrationImplementation(libs.guice)
    integrationImplementation(libs.rsprot.api)
}

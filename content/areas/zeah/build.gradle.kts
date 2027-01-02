plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.collectionLog)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.content.drops)
    integrationImplementation(projects.engine.game)
    integrationImplementation(projects.engine.map)
}

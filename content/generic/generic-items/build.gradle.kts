plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.content.drops)

    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.invtx)
    integrationImplementation(projects.content.drops)

    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.areaChecker)
    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.market)
    testImplementation(projects.api.random)
    testImplementation(projects.engine.routefinder)
}

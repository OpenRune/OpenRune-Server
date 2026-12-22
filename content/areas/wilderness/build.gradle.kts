plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.death)
    implementation(projects.api.player)
    implementation(projects.api.scriptAdvanced)
    implementation(projects.api.attr)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.utils.utilsVars)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.collectionLog)
    // deps:keep The relog test restores saved varps through the Int2IntMap backing.
    integrationImplementation(libs.fastutil)
    integrationImplementation(projects.api.account)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.content.drops)
    testImplementation(libs.jackson.databind)
    testImplementation(projects.api.account)
    testImplementation(projects.api.deathPlugin)
    testImplementation(projects.api.instances)
    testImplementation(projects.api.market)
    testImplementation(projects.api.registry)
    testImplementation(projects.api.repo)
    testImplementation(projects.api.serverConfig)
}

plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

kotlin {
    target.compilations.named("integration") {
        associateWith(target.compilations.getByName("main"))
    }
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatManager)
    implementation(projects.api.death)
    implementation(projects.api.invtx)
    implementation(projects.api.mechanics.toxins)
    implementation(projects.api.player)
    implementation(projects.api.scriptAdvanced)
    implementation(projects.api.spells)
    implementation(projects.api.attr)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.utils.utilsVars)
    implementation(projects.content.drops)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.interfaces.collectionLog)
    // deps:keep The relog test restores saved varps through the Int2IntMap backing.
    integrationImplementation(libs.fastutil)
    integrationImplementation(projects.api.account)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.invStorage)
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
    testImplementation(projects.api.testing.testCapture)
    testImplementation(projects.content.travel.mapTransports)
}

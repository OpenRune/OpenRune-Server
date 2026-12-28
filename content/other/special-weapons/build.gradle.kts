plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.combat.combatManager)
    implementation(projects.api.mechanics.toxins)
    implementation(projects.api.repo)
    implementation(projects.api.weapons)

    integrationImplementation(projects.api.objCharges)
    integrationImplementation(projects.api.player)
    integrationImplementation(projects.api.repo)
    integrationImplementation(projects.engine.game)

    testImplementation(projects.api.death)
    testImplementation(projects.api.market)
    testImplementation(projects.api.player)
    testImplementation(projects.api.repo)
    testImplementation(projects.api.serverConfig)
    testImplementation(projects.engine.game)
}

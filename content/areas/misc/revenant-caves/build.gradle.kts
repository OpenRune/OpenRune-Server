plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    api(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatFormulas)
    api(projects.api.death)
    implementation(projects.api.npc)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.random)
    implementation(projects.api.repo)

    integrationImplementation(projects.api.combat.combatWeapon)
    integrationImplementation(projects.api.areaChecker)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.deathPlugin)
    integrationImplementation(projects.api.player)
    integrationImplementation(projects.api.repo)
    integrationImplementation(projects.content.areas.wilderness)
    integrationImplementation(projects.engine.game)
}

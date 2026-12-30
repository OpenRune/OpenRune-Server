plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

dependencies {
    testImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.combat.combatWeapon)
}

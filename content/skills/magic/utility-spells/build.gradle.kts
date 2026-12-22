plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatManager)
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.script)
    implementation(projects.api.spells)
    implementation(projects.content.skills.farming)
    integrationImplementation(projects.api.combat.combatCommons)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.api.spells)
    integrationImplementation(projects.api.spellsRunes)
}

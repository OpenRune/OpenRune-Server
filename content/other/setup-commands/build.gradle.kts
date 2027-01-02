plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.npc)
    implementation(projects.api.spellsAutocast)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.skills.magic.runePouch)
    implementation(projects.engine.utilsBits)
    testImplementation(projects.api.invStorage)
}

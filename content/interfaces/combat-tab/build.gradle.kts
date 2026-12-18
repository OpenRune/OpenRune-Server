plugins {
    id("base-conventions")

}

dependencies {
    implementation(projects.api.combat.combatWeapon)
    implementation(projects.api.scriptAdvanced)
    implementation(projects.api.specials)
    implementation(projects.api.spells)
    implementation(projects.api.spellsAutocast)
}

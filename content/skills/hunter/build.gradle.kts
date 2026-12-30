plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.dropTable)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.spells)
    implementation(projects.api.utils.utilsSkills)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.other.pets)
    implementation(projects.content.other.treasureTrails)
    implementation(projects.api.death)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.quest)
    implementation(projects.content.skills.crafting)
    implementation(projects.content.skills.magic.spellAttacks)
    implementation(projects.content.skills.magic.telekineticGrab)
    testImplementation(projects.api.invPlugin)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.registry)
}

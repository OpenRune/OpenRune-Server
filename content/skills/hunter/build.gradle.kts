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
    implementation(projects.api.utils.utilsTime)
    implementation(projects.content.other.consumables)
    implementation(projects.content.travel.mapTransports)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.other.pets)
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.other.treasureTrails)
    implementation(projects.api.death)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.quest)
    implementation(projects.content.skills.utils)
    implementation(projects.content.skills.crafting)
    testImplementation(projects.api.invPlugin)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.registry)
}

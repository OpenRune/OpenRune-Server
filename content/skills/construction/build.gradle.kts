plugins {
    id("base-conventions")
}

// `ServerCacheManager.init` resolves `.data/cache` relative to the working directory.
tasks.test {
    workingDir = rootDir
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.death)
    implementation(projects.api.instances)
    implementation(projects.api.invtx)
    implementation(projects.api.registry)
    implementation(projects.api.scriptAdvanced)
    implementation(projects.api.spells)
    implementation(projects.api.spellsRunes)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatWeapon)
    implementation(projects.api.combat.combatManager)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.other.pets)
    implementation(projects.content.quest)
    implementation(projects.content.skills.crafting)
    testImplementation(projects.api.invStorage)
}

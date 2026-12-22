plugins {
    id("base-conventions")
}

// `ServerCacheManager.init` resolves `.data/cache` relative to the working directory.
tasks.test {
    workingDir = rootDir
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.registry)
    implementation(projects.api.spells)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatWeapon)
    implementation(projects.api.combat.combatManager)
    implementation(projects.content.other.pets)
    testImplementation(projects.api.invStorage)
}

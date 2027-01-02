plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.combat.combatManager)
    implementation(projects.api.instances)
    implementation(projects.api.objCharges)
    implementation(projects.api.npc)
    implementation(projects.api.player)
    implementation(projects.api.repo)
    implementation(projects.api.specials)
}

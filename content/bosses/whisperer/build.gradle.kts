plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.bosses)
    implementation(projects.api.player)
    implementation(projects.api.npc)
    implementation(projects.api.instances)
    implementation(projects.api.repo)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.death)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.invtx)
}

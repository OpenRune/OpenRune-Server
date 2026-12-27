plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.bosses)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.random)
    implementation(projects.engine.game)
    implementation(projects.engine.plugin)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.testing.testRandom)
}

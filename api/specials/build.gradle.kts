plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    api(projects.api.death)
    implementation(projects.api.attr)
    implementation(projects.api.config)
    implementation(projects.api.random)
    implementation(projects.api.generated)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatManager)
    implementation(projects.api.combat.combatWeapon)
    implementation(projects.api.npc)
    implementation(projects.api.player)
    implementation(projects.api.script)

    implementation(projects.api.utils.utilsVars)
    implementation(projects.engine.events)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.plugin)

    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.invtx)
    testImplementation(projects.engine.annotations)
}

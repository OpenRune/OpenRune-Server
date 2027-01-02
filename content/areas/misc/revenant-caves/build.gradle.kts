plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

kotlin {
    target.compilations.named("integration") {
        associateWith(target.compilations.getByName("main"))
    }
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.bosses)
    api(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatFormulas)
    api(projects.api.death)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.npc)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.random)
    implementation(projects.api.repo)
    implementation(projects.content.drops)

    integrationImplementation(projects.api.combat.combatWeapon)
    integrationImplementation(projects.api.areaChecker)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.deathPlugin)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.player)
    integrationImplementation(projects.api.repo)
    integrationImplementation(projects.content.areas.wilderness)
    integrationImplementation(projects.content.drops)
    integrationImplementation(projects.engine.game)
}

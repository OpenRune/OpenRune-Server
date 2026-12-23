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
    implementation(projects.api.bosses)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.config)
    implementation(projects.api.death)
    implementation(projects.api.instances)
    implementation(projects.api.invtx)
    implementation(projects.api.npc)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.random)
    implementation(projects.api.repo)
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.other.pets)
    implementation(projects.content.skills.slayer)
    integrationImplementation(libs.mockk)
    integrationImplementation(projects.api.account)
    integrationImplementation(projects.api.db)
    integrationImplementation(projects.server.services)
    integrationImplementation(projects.api.registry)
    integrationImplementation(projects.api.deathPlugin)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.api.hitPlugin)
    integrationImplementation(projects.api.music)
    integrationImplementation(projects.engine.coroutine)
}

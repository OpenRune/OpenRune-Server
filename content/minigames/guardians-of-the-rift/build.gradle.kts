plugins {
    id("base-conventions")
    id("integration-test-suite")
}

kotlin {
    target.compilations.named("integration") {
        associateWith(target.compilations.getByName("main"))
    }
}

dependencies {
    api(projects.api.player)
    api(projects.api.random)
    api(projects.api.registry)
    api(projects.api.repo)
    api(projects.content.interfaces.bank)
    api(projects.content.other.pets)
    api(projects.engine.game)
    api(projects.engine.routefinder)
    implementation(projects.api.config)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.gameProcess)
    implementation(projects.api.generated)
    implementation(projects.api.invtx)
    implementation(projects.api.npc)
    implementation(projects.api.script)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.interfaces.depositBox)
    implementation(projects.content.interfaces.omnishop)
    implementation(projects.content.quest)
    implementation(projects.content.skills.mining)
    implementation(projects.content.skills.runecrafting)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.music)
}

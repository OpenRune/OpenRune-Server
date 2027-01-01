plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.areaChecker)
    implementation(projects.api.bossHpBarPlugin)
    implementation(projects.api.bosses)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.combat.combatFormulas)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.instances)
    implementation(projects.api.registry)
    implementation(projects.api.specials)
    implementation(projects.api.mechanics.toxins)
    implementation(libs.rsprot.api)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.other.consumables)
    implementation(projects.content.other.gravestones)
    implementation(projects.content.other.pets)
}

dependencies {
    testImplementation(projects.api.account)
    testImplementation(projects.api.invPlugin)
    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.invStorage)
}

dependencies {
    integrationImplementation(projects.api.combat.combatWeapon)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.pluginCommons)
    integrationImplementation(projects.content.interfaces.collectionLog)
    integrationImplementation(projects.content.other.pets)
    integrationImplementation(projects.content.other.consumables)
    integrationImplementation(libs.mockk)
    integrationImplementation(libs.rsprot.api)
}

kotlin.target.compilations.named("integration") {
    associateWith(kotlin.target.compilations.getByName("main"))
}

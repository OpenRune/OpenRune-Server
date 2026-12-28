plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.registry)
    implementation(projects.content.quest)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.interfaces.omnishop)
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.drops)
    implementation(projects.content.other.consumables)
    implementation(projects.api.mechanics.toxins)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.combat.combatFormulas)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatManager)
    implementation(projects.api.spells)
    implementation(projects.api.generated)
    implementation(libs.rsprot.api)
    integrationImplementation(libs.mockk)
    integrationImplementation(projects.api.account)
    integrationImplementation(projects.api.attr)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.db)
    integrationImplementation(projects.api.pluginCommons)
    integrationImplementation(projects.api.registry)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.content.quest)
    integrationImplementation(projects.content.interfaces.bank)
    integrationImplementation(projects.content.interfaces.logoutTab)
    integrationImplementation(projects.content.interfaces.omnishop)
    integrationImplementation(projects.content.other.consumables)
    integrationImplementation(projects.content.other.treasureTrails)
    integrationImplementation(projects.content.drops)
    integrationImplementation(projects.content.areas.city.karamja)
    integrationImplementation(projects.server.services)
    integrationImplementation(projects.api.dropTable)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.hitPlugin)
}

// The stubbed ServerCacheManager keeps every call the tests make, about 3.2GB by the end of the run.
tasks.withType<Test>().configureEach {
    maxHeapSize = "4g"
}

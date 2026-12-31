plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.invtx)
    implementation(projects.api.npc)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.repo)
    implementation(projects.api.route)
    implementation(projects.content.drops)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.other.pets)
    implementation(projects.content.quest)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.generated)
    integrationImplementation(libs.guice)
    integrationImplementation(libs.rsprot.api)
    integrationImplementation(projects.content.drops)
    integrationImplementation(projects.content.quest)
}

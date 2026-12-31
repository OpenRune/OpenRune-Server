plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.random)
    implementation(projects.api.repo)
    implementation(projects.api.route)
    implementation(projects.api.utils.utilsTime)
    implementation(projects.content.drops)
    implementation(projects.content.quest)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.api.repo)
    integrationImplementation(projects.api.utils.utilsTime)
    integrationImplementation(projects.content.drops)
    integrationImplementation(libs.guice)
}

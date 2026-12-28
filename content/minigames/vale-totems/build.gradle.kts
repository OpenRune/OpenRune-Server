plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.gameProcess)
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.random)
    implementation(projects.api.registry)
    implementation(projects.api.repo)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.omnishop)
    implementation(projects.content.quest)
    implementation(projects.content.skills.utils)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.content.drops)
    integrationImplementation(projects.api.generated)
    integrationImplementation(libs.guice)
}

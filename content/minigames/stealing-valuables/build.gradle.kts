plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.other.pets)
    implementation(projects.content.quest)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.api.pluginCommons)
    integrationImplementation(projects.content.drops)
    integrationImplementation(libs.guice)
}

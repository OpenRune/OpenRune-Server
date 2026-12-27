plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.death)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.npc)
    implementation(projects.api.repo)
    implementation(projects.content.drops)
    implementation(projects.content.other.pets)
    implementation(projects.content.quest)
    implementation(projects.content.skills.mining)
    implementation(projects.content.skills.utils)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.dropTablePlugin)
    integrationImplementation(projects.content.drops)
    integrationImplementation(projects.api.net)
}

plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.shops)
    implementation(projects.content.areas.wilderness)
    implementation(projects.content.minigames.guardiansOfTheRift)
    implementation(projects.content.quest)
    implementation(projects.content.skills.mining)
    implementation(projects.content.skills.runecrafting)
    implementation(projects.content.skills.woodcutting)
    implementation(projects.content.travel.mapTransports)
    integrationImplementation(projects.content.areas.wilderness)
    integrationImplementation(projects.content.quest)
    integrationImplementation(projects.content.skills.runecrafting)
    integrationImplementation(projects.engine.coroutine)
}

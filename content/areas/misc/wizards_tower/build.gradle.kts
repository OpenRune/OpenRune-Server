plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.content.minigames.guardiansOfTheRift)
    implementation(projects.content.quest)
    implementation(projects.content.skills.runecrafting)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.content.areas.city.varrock)
    integrationImplementation(projects.content.quest)
}

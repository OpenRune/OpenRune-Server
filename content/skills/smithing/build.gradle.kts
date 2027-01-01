plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.invStorage)
    implementation(projects.api.attr)
    implementation(projects.content.skills.utils)
    implementation(projects.content.skills.crafting)
    implementation(projects.content.quest)
    integrationImplementation(projects.api.invPlugin)
    integrationImplementation(projects.api.pluginCommons)
    integrationImplementation(projects.content.skills.crafting)
}

plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.content.other.pets)
    implementation(projects.content.quest)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.registry)
}

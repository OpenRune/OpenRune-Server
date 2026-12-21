plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    testImplementation(projects.api.invPlugin)
    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.registry)
    implementation(projects.api.shops)
    implementation(projects.content.other.plankSack)
    implementation(projects.content.skills.utils)
}

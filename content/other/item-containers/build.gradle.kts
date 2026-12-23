plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.invStorage)
    testImplementation(projects.api.registry)
}

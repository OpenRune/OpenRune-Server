plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    testImplementation(projects.api.invStorage)
    implementation(projects.api.areaChecker)
    implementation(projects.api.death)
    implementation(projects.content.other.gravestones)
}

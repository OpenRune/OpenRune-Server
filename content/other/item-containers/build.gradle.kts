plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.invStorage)
    implementation(projects.api.pluginCommons)
    testImplementation(projects.api.registry)
    testImplementation(libs.guice)
}

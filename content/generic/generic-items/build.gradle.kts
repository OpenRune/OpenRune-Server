plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.areaChecker)
    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.market)
    testImplementation(projects.api.random)
    testImplementation(projects.api.registry)
    testImplementation(projects.engine.routefinder)
}

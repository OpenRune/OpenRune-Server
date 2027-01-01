plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.death)
    implementation(projects.api.generated)
    implementation(projects.api.player)
    implementation(projects.api.repo)
    implementation(projects.content.quest)
    implementation(projects.content.skills.slayer)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.utilsBits)
    integrationImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.invtx)
    integrationImplementation(projects.engine.utilsBits)
}

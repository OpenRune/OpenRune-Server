plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.scriptAdvanced)
    implementation(projects.content.quest)
    implementation(projects.content.travel.mapTransports)
    integrationImplementation(projects.api.shops)
    integrationImplementation(projects.engine.game)
}

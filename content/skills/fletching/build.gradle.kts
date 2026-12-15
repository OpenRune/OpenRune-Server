plugins {
    id("base-conventions")
    id("integration-test-suite")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.player)
    implementation(projects.api.pluginCommons)
    implementation(projects.content.quest)
    implementation(projects.content.skills.utils)
    testImplementation(projects.api.invStorage)
    integrationImplementation(libs.rsprot.api)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.content.quest)
    integrationImplementation(projects.content.skills.utils)
}

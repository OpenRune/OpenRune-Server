plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.bottomlessMilk)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.content.quest)
    integrationImplementation(projects.api.death)
}

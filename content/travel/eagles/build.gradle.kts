plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.content.quest)
    implementation(projects.content.travel.teleports)
}

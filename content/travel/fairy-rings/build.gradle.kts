plugins {
    id("base-conventions")
}

dependencies {
    implementation(projects.api.generated)
    implementation(projects.api.player)
    implementation(projects.content.quest)
    implementation(projects.engine.map)
}

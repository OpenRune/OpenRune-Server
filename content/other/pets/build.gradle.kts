plugins {
    id("base-conventions")
}

dependencies {
    implementation(projects.api.bottomlessMilk)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.content.quest)
}

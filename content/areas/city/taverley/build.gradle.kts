plugins {
    id("base-conventions")
}

dependencies {
    implementation(projects.content.quest)
    implementation(projects.api.dropTable)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.content.drops)
    implementation(projects.content.generic.genericLocs)
}

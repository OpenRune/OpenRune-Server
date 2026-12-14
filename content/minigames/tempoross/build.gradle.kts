plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.config)
    implementation(projects.api.db)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.instances)
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.pluginCommons)
    implementation(projects.api.random)
    implementation(projects.api.repo)
    implementation(projects.content.drops)
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.interfaces.omnishop)
    implementation(projects.content.other.pets)
    implementation(projects.content.skills.fishing)
    implementation(projects.content.skills.utils)
    testImplementation(libs.mockk)
    testImplementation(projects.api.invStorage)
}

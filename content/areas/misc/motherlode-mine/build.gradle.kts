plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.pluginCommons)
    implementation(projects.api.attr)
    implementation(projects.api.utils.utilsSkills)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.skills.mining)
    testImplementation(projects.api.account)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.invtx)
    testImplementation(projects.api.player)
    testImplementation(projects.api.random)
    testImplementation(projects.api.repo)
    testImplementation(projects.api.stats.xpmod)
    testImplementation(libs.fastutil)
    testImplementation(libs.mockk)
}

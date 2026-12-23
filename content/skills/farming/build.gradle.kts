plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.generated)
    implementation(projects.api.player)
    implementation(projects.api.registry)
    implementation(projects.api.script)
    implementation(projects.api.serverConfig)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.quest)
    implementation(projects.content.skills.woodcutting)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.gameProcess)
    testImplementation(libs.rsprot.api)
}

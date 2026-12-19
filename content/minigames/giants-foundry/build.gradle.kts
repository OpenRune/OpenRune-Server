plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.config)
    implementation(projects.api.death)
    implementation(projects.api.instances)
    implementation(projects.api.invtx)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.random)
    implementation(projects.api.registry)
    implementation(projects.api.repo)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.quest)
    implementation(projects.content.skills.smithing)
    implementation(projects.content.skills.utils)
    testImplementation(projects.api.mechanics.burn)
    testImplementation(projects.api.areaChecker)
    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.market)
    testImplementation(projects.api.serverConfig)
    testImplementation(projects.api.utils.utilsLogging)
    testImplementation(libs.rsprot.api)
}

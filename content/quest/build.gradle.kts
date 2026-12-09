plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.instances)
    testImplementation(libs.mockk)
    testImplementation(projects.api.invPlugin)
    testImplementation(projects.api.objCharges)
    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.net)
    testImplementation(projects.api.realm)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.registry)
    testImplementation(libs.fastutil)
    implementation(projects.content.bosses.moonsOfPeril)
    implementation(projects.content.other.sawmill)
    implementation(projects.api.pluginCommons)
    implementation(projects.api.attr)
    implementation(projects.api.bottomlessMilk)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.api.areaChecker)
    implementation(projects.api.death)
    implementation(projects.api.serverConfig)
    implementation(projects.api.registry)
    implementation(projects.api.shops)
    implementation(libs.rsprot.api)
}

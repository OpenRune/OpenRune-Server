plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.attr)
    implementation(projects.api.invStorage)
    implementation(projects.api.pluginCommons)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.quest)
    implementation(projects.content.skills.utils)
    implementation(projects.engine.utilsBits)
    testImplementation(projects.api.registry)
    testImplementation(projects.content.interfaces.depositBox)
    testImplementation(libs.fastutil)
    testImplementation(libs.mockk)
    testImplementation(libs.rsprot.api)
}

plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.pluginCommons)
    implementation(projects.api.attr)
    implementation(projects.api.death)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.quest)
    implementation(projects.content.skills.utils)
    implementation(projects.engine.utilsBits)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.attr)
    integrationImplementation(projects.api.pluginCommons)
}

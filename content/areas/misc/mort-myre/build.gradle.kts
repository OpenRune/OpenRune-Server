plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.death)
    implementation(projects.api.hunt)

    integrationImplementation(projects.api.hitPlugin)
    integrationImplementation(projects.api.invStorage)
}

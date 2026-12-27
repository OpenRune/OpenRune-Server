plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.areaChecker)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.death)
    implementation(projects.api.hunt)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.quest)

    integrationImplementation(projects.api.hitPlugin)
    integrationImplementation(projects.api.invStorage)
}

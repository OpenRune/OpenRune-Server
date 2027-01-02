plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    api(projects.api.instances)
    implementation(projects.api.areaChecker)
    implementation(projects.api.attr)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.hunt)
    implementation(projects.api.instances)
    implementation(projects.api.registry)
    implementation(projects.engine.utilsBits)
    testImplementation(projects.api.account)
    testImplementation(projects.server.services)
}

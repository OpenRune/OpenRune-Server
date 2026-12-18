plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.api.pluginCommons)
    integrationImplementation(projects.api.combat.combatWeapon)
    implementation(projects.content.interfaces.screenHighlight)
}

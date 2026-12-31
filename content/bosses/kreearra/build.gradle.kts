plugins {
    id("base-conventions")

}

dependencies {
    implementation(projects.api.bosses)
    implementation(projects.api.instances)
    implementation(projects.content.areas.godwars)
    implementation(projects.api.death)
    implementation(projects.api.combat.combatWeapon)
}

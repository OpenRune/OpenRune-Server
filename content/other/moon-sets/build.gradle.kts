plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.api.specials)
    implementation(projects.api.spells)
    implementation(projects.api.mechanics.burn)
    implementation(projects.api.weapons)
}

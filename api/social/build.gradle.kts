plugins {
    id("base-conventions")
}

dependencies {
    implementation(projects.api.playerOutput)
    implementation(projects.engine.game)
}

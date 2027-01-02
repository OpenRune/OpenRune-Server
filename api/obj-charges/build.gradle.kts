plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.api.invtx)
    implementation(projects.engine.game)
    implementation(projects.engine.plugin)
    implementation(projects.engine.utilsBits)
}

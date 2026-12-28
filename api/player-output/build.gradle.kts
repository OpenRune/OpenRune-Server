plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    api(libs.rsprot.api)
    implementation(projects.api.config)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
}

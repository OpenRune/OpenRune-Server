plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    api(libs.jackson.databind)
    implementation(libs.jackson.module.kotlin)
    implementation(projects.api.realm)
    implementation(projects.engine.map)
    implementation(projects.engine.module)
}

plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    api(libs.guice)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.module.kotlin)
}

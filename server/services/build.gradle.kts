plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.kotlin.coroutines.core)
    implementation(libs.kotlin.inline.logger)
}

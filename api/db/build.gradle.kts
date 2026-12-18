plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.embedded.postgres)
    runtimeOnly(libs.postgres.linux.arm64)
    implementation(libs.openrune.central.common)
    implementation(libs.kotlin.inline.logger)
    runtimeOnly(libs.logback.classic)
    implementation(libs.guice)
    implementation(libs.kotlin.coroutines.core)
    implementation(libs.postgresql)
    implementation(projects.api.serverConfig)
    implementation(projects.engine.game)
    implementation(projects.engine.module)
    implementation(projects.server.services)
}

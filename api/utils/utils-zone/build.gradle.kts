plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    api(libs.fastutil)
    api(libs.netty.buffer)
    api(libs.rsprot.api)
    implementation(projects.api.registry)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
}

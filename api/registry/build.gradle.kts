plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    api(libs.fastutil)
    api(libs.rsprot.api)
    implementation(projects.api.account)
    implementation(projects.api.playerOutput)
    implementation(projects.engine.events)
    implementation(projects.engine.game)
    implementation(projects.engine.map)
    implementation(projects.engine.routefinder)
    testImplementation(projects.api.testing.testFactory)
}

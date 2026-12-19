plugins {
    id("base-conventions")

}

dependencies {
    implementation(projects.api.config)
    implementation(projects.engine.game)
    implementation(projects.engine.module)
}

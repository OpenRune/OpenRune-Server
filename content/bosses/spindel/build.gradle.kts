plugins {
    id("base-conventions")

}

dependencies {
    implementation(projects.api.bosses)
    implementation(projects.api.instances)
    implementation(projects.content.areas.wilderness)
}

plugins {
    id("base-conventions")
}

dependencies {
    implementation(projects.api.bosses)
    implementation(projects.api.generated)
    implementation(projects.api.instances)
    implementation(projects.content.travel.mapTransports)
}

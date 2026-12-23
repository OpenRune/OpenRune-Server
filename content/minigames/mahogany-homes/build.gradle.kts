plugins {
    id("base-conventions")
    id("integration-test-suite")
}

kotlin {
    target.compilations.named("integration") {
        associateWith(target.compilations.getByName("main"))
    }
}

dependencies {
    api(projects.api.player)
    implementation(projects.api.generated)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.generic.genericNpcs)
    integrationImplementation(projects.api.invStorage)
    integrationImplementation(projects.content.other.plankSack)
}

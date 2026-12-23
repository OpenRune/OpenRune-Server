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
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.invtx)
}

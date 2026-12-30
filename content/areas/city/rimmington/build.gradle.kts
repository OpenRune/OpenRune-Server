plugins {
    id("base-conventions")
    id("integration-test-suite")
}

dependencies {
    implementation(projects.content.other.savedAppearance)
    integrationImplementation(projects.engine.coroutine)
}

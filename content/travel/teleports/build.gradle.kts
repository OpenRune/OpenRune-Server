plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
    id("integration-test-suite")
}

kotlin {
    target.compilations.named("integration") {
        associateWith(target.compilations.getByName("main"))
    }
}

dependencies {
    implementation(projects.content.quest)

    testImplementation(projects.api.invPlugin)
    testImplementation(projects.api.invStorage)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.api.generated)
    integrationImplementation(projects.content.quest)
    testImplementation(projects.api.registry)
}

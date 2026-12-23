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
    implementation(projects.api.bosses)
    implementation(projects.api.generated)
    implementation(projects.content.interfaces.collectionLog)
    implementation(projects.content.skills.woodcutting)
}

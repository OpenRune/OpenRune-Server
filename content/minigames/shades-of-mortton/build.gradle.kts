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
    implementation(projects.api.combat.combatFormulas)
    implementation(projects.content.skills.utils)

    integrationImplementation(projects.api.generated)
}

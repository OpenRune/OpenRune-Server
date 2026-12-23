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
    implementation(projects.content.other.achievementDiaries)
    implementation(projects.content.quest)
    implementation(projects.content.skills.runecrafting)
}

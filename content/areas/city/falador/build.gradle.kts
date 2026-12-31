plugins {
    id("base-conventions")
    id("game-cache-test-conventions")
}

dependencies {
    implementation(projects.content.other.savedAppearance)
    implementation(projects.content.quest)
}

tasks.test {
    inputs.file(rootProject.file("game.example.yml"))
}

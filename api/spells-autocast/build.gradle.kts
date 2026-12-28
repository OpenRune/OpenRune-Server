plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(projects.api.config)
    implementation(projects.api.generated)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.player)
    implementation(projects.api.playerOutput)
    implementation(projects.api.utils.utilsVars)



    implementation(projects.engine.game)
    implementation(projects.engine.plugin)
}

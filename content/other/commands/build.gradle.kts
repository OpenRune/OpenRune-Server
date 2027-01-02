plugins {
    id("base-conventions")
}

dependencies {
    implementation(projects.api.account)
    implementation(projects.api.areaChecker)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.instances)
    implementation(projects.api.registry)
    implementation(projects.api.db)
    implementation(projects.api.dbGateway)
    implementation(projects.api.mechanics.burn)
    implementation(projects.api.mechanics.toxins)
    implementation(projects.api.realm)
    implementation(projects.api.spellsAutocast)

    implementation(projects.api.utils.utilsFormat)
    implementation(projects.api.utils.utilsSystem)
    implementation(projects.content.skills.magic.arceuusSpells)
    implementation(projects.engine.utilsBits)
}

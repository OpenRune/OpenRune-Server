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
    implementation(projects.api.instances)
    testImplementation(projects.api.invPlugin)
    testImplementation(projects.api.objCharges)
    testImplementation(projects.api.gameProcess)
    testImplementation(projects.api.net)
    testImplementation(projects.api.realm)
    testImplementation(projects.api.invStorage)
    testImplementation(projects.api.registry)
    implementation(projects.content.bosses.moonsOfPeril)
    implementation(projects.content.other.sawmill)
    implementation(projects.content.skills.utils)
    implementation(projects.content.interfaces.bank)
    implementation(projects.content.interfaces.worldmap)
    implementation(projects.api.attr)
    implementation(projects.api.bottomlessMilk)
    implementation(projects.content.generic.genericLocs)
    implementation(projects.content.travel.mapTransports)
    implementation(projects.api.areaChecker)
    implementation(projects.api.death)
    implementation(projects.api.dropTablePlugin)
    implementation(projects.api.bosses)
    implementation(projects.api.combat.combatCommons)
    implementation(projects.api.combat.combatFormulas)
    implementation(projects.api.serverConfig)
    implementation(projects.api.registry)
    implementation(projects.api.shops)
    implementation(projects.api.spells)
    implementation(projects.engine.utilsBits)
    implementation(libs.rsprot.api)
    integrationImplementation(projects.api.combat.combatWeapon)
    integrationImplementation(projects.api.death)
    integrationImplementation(projects.api.deathPlugin)
    integrationImplementation(projects.api.hitPlugin)
    integrationImplementation(projects.api.music)
    integrationImplementation(projects.api.net)
    integrationImplementation(projects.api.objPlugin)
    integrationImplementation(projects.api.registry)
    integrationImplementation(libs.rsprot.api)
}

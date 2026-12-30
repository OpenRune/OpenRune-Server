package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class HunterTrapPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            HunterTrapsTable.hunterTraps(),
            HunterNetTrapTable.netTraps(),
            HunterDeadfallTable.deadfalls(),
            HunterPitfallTable.pitfalls(),
            HunterPouchTable.pouches(),
            HunterActivityTables.netTrap(),
            HunterActivityTables.deadfallRules(),
            HunterActivityTables.pitfallRules(),
            HunterTrapCreaturesTable.hunterTrapCreatures(),
            HunterActivityTables.monkeyTrap(),
            HunterActivityTables.stymphike(),
            HunterActivityTables.crabTrapBuild(),
            HunterCrabTrapTable.crabTraps(),
            HunterActivityTables.goatPit(),
            HunterActivityTables.outfit(),
            HunterLeonBoltTable.leonBolts(),
            HunterActivityTables.rabbitSnare(),
            HunterActivityTables.herbiboar(),
            HunterActivityTables.trapRules(),
            HunterTrackingTable.tracking(),
            HunterActivityTables.trackingRules(),
            HunterFalconryTable.falconry(),
            HunterActivityTables.falconryFees(),
            HunterActivityTables.falconryRules(),
            HunterActivityTables.birdHouse(),
            HunterActivityTables.crystalImpling(),
            HunterActivityTables.butterflyRules(),
            HunterActivityTables.implingRules(),
        )
}

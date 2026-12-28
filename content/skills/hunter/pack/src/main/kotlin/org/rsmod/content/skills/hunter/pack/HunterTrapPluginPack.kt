package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class HunterTrapPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            HunterTrapsTable.hunterTraps(),
            HunterTrapCreaturesTable.hunterTrapCreatures(),
            HunterActivityTables.outfit(),
            HunterActivityTables.rabbitSnare(),
            HunterActivityTables.trapRules(),
            HunterNetTrapTable.netTraps(),
            HunterDeadfallTable.deadfalls(),
            HunterPitfallTable.pitfalls(),
            HunterPouchTable.pouches(),
            HunterActivityTables.netTrap(),
            HunterActivityTables.deadfallRules(),
            HunterActivityTables.pitfallRules(),
            HunterTrackingTable.tracking(),
            HunterActivityTables.trackingRules(),
            HunterFalconryTable.falconry(),
            HunterActivityTables.falconryFees(),
            HunterActivityTables.falconryRules(),
        )
}

package org.rsmod.content.minigames.tempoross.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class TemporossPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            TemporossRewardTables.uniques(),
            TemporossRewardTables.main(),
            TemporossRewardTables.fishBands(),
            TemporossRewardTables.casketRewards(),
        )
}

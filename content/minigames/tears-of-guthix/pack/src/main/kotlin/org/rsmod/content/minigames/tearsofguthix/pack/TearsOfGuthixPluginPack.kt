package org.rsmod.content.minigames.tearsofguthix.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class TearsOfGuthixPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(TearsRewardTable.rewards())
}

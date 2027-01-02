package org.rsmod.content.minigames.blastfurnace.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class BlastFurnacePluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(BlastFurnaceTables.ores(), BlastFurnaceTables.bars())
}

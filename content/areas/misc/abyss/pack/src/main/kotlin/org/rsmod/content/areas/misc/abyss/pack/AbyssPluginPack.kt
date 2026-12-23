package org.rsmod.content.areas.misc.abyss.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class AbyssPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(AbyssEntrancesTable.entrances())
}

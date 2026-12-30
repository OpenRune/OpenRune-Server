package org.rsmod.content.minigames.sorceressgarden.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class SorceressGardenPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(SorceressGardenTable.gardens())
}

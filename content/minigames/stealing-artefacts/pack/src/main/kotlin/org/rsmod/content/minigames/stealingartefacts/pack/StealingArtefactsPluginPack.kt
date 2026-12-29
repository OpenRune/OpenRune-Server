package org.rsmod.content.minigames.stealingartefacts.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class StealingArtefactsPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(StealingArtefactsHousesTable.houses())
}

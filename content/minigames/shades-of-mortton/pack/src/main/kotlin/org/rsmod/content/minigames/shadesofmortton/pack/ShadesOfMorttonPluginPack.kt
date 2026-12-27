package org.rsmod.content.minigames.shadesofmortton.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class ShadesOfMorttonPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(PyreTables.pyres(), PyreTables.remains())
}

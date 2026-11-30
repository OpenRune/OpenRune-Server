package org.rsmod.content.other.itemcontainers.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class ItemContainersPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(ItemContainersTable.containers())
}

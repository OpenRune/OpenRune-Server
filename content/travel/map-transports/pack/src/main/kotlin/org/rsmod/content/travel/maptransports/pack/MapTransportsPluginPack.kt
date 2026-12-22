package org.rsmod.content.travel.maptransports.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class MapTransportsPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(TeleportLeversTable.levers(), MapTransportStylesTable.styles())
}

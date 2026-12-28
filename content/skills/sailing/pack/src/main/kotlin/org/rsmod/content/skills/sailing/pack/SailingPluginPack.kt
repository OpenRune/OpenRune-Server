package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

/** Packs Sailing's server configs and charting data, and the client script that locks the cargo hold's tools. */
class SailingPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(ChartingSpotsTable.spots())
}

package org.rsmod.content.minigames.mahoganyhomes.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class MahoganyHomesPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            MahoganyHomesClients.clients(),
            MahoganyHomesTables.tiers(),
            MahoganyHomesTables.supplies(),
        )
}

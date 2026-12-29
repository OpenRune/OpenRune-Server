package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class AerialFishingPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(HunterAerialFishingTable.aerialFishing(), HunterAerialFishingTable.shores())
}

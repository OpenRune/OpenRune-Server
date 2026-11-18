package org.rsmod.content.minigames.mixology.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class MixologyPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(MixologyTables.potions(), PotionStorageTable.potions())
}

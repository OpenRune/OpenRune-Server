package org.rsmod.content.minigames.roguesden.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class RoguesDenPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            RoguesDenSectionTable.sections(),
            RoguesDenHazardTables.traps(),
            RoguesDenHazardTables.sweepers(),
        )
}

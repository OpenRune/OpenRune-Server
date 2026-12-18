package org.rsmod.content.bosses.giantmole.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class GiantMolePluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            GiantMoleTable.hills(),
            GiantMoleTable.burrowPoints(),
            GiantMoleTable.extraLightSources(),
        )
}

package org.rsmod.content.areas.misc.fossilisland.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class FossilIslandPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            FossilIslandTables.fossils(),
            FossilIslandTables.sizes(),
            FossilIslandTables.buildings(),
            NotebookTables.notes(),
            NotebookTables.entries(),
        )
}

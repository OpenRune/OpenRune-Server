package org.rsmod.content.minigames.arceuuslibrary.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class ArceuusLibraryPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            LibraryBookTable.books(),
            LibraryOrderTable.orders(),
            LibraryCustomerTable.customers(),
        )
}

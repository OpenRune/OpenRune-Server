package org.rsmod.content.minigames.gnomerestaurant.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class GnomeRestaurantPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            GnomeTrainingTable.tasks(),
            GnomeOrderTable.orders(),
            GnomeCustomerTable.customers(),
        )
}

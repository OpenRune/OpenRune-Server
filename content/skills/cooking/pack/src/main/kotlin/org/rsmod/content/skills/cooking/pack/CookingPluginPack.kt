package org.rsmod.content.skills.cooking.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class CookingPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            GnomeCookingTables.bases(),
            GnomeCookingTables.dishes(),
            GnomeCookingTables.ranges(),
            GnomeCocktailTables.cocktails(),
            GnomeCocktailTables.fruit(),
        )
}

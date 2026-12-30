package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterPellemArmourTable {
    const val RECIPE = 0
    const val FEE = 1
    const val LABEL = 2
    const val FURS = 3

    fun pellemArmour() =
        dbTable("dbtable.hunter_pellem_armour", serverOnly = true) {
            column("recipe", RECIPE, VarType.DBROW)
            column("fee", FEE, VarType.INT)
            column("label", LABEL, VarType.STRING)
            column("furs", FURS, VarType.STRING)

            fun piece(row: String, recipe: String, fee: Int, label: String, furs: String) =
                row(row) {
                    columnRSCM(RECIPE, recipe)
                    column(FEE, fee)
                    column(LABEL, label)
                    column(FURS, furs)
                }

            piece("dbrow.hunter_pellem_armour_top", "dbrow.crafting_mixed_hide_top", 20_000, "a mixed hide top", "two sunlight antelope fur")
            piece("dbrow.hunter_pellem_armour_legs", "dbrow.crafting_mixed_hide_legs", 20_000, "some mixed hide legs", "three fox fur")
            piece("dbrow.hunter_pellem_armour_boots", "dbrow.crafting_mixed_hide_boots", 17_500, "some mixed hide boots", "one sunlight antelope fur")
            piece("dbrow.hunter_pellem_armour_cape", "dbrow.crafting_mixed_hide_cape", 20_000, "a mixed hide cape", "one jaguar fur")
        }
}

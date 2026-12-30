package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterLeonBoltTable {
    const val RECIPE = 0
    const val FEE = 1
    const val LABEL = 2

    fun leonBolts() =
        dbTable("dbtable.hunter_leon_bolts", serverOnly = true) {
            column("recipe", RECIPE, VarType.DBROW)
            column("fee", FEE, VarType.INT)
            column("label", LABEL, VarType.STRING)

            fun bolt(row: String, recipe: String, fee: Int, label: String) =
                row(row) {
                    columnRSCM(RECIPE, recipe)
                    column(FEE, fee)
                    column(LABEL, label)
                }

            bolt(
                "dbrow.hunter_leon_bolts_kebbit",
                "dbrow.fletching_huntingbow_bolts_from_huntingbeast_spike",
                20,
                "6 kebbit bolts",
            )
            bolt(
                "dbrow.hunter_leon_bolts_long",
                "dbrow.fletching_huntingbow_bigbolts_from_huntingbeast_bigspike",
                40,
                "6 long kebbit bolts",
            )
        }
}

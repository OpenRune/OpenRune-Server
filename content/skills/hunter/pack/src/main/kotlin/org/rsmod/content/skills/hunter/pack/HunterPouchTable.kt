package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterPouchTable {
    const val CLOSED = 0
    const val OPEN = 1
    const val CAPACITY = 2
    const val INV = 3

    private const val FUR = "inv.hunter_fur_pouch"
    private const val MEAT = "inv.hunter_meat_pouch"

    fun pouches() =
        dbTable("dbtable.hunter_pouches", serverOnly = true) {
            column("closed", CLOSED, VarType.OBJ)
            column("open", OPEN, VarType.OBJ)
            column("capacity", CAPACITY, VarType.INT)
            column("inv", INV, VarType.INV)

            fun pouch(row: String, closed: String, open: String, capacity: Int, inv: String) =
                row(row) {
                    columnRSCM(CLOSED, closed)
                    columnRSCM(OPEN, open)
                    column(CAPACITY, capacity)
                    columnRSCM(INV, inv)
                }

            pouch("dbrow.hunter_pouch_fur_small", "obj.hg_furpouch_small", "obj.hg_furpouch_small_open", 14, FUR)
            pouch("dbrow.hunter_pouch_fur_medium", "obj.hg_furpouch_med", "obj.hg_furpouch_med_open", 21, FUR)
            pouch("dbrow.hunter_pouch_fur_large", "obj.hg_furpouch_large", "obj.hg_furpouch_large_open", 28, FUR)
            pouch("dbrow.hunter_pouch_meat_small", "obj.hg_meatpouch_small", "obj.hg_meatpouch_small_open", 14, MEAT)
            pouch("dbrow.hunter_pouch_meat_large", "obj.hg_meatpouch_large", "obj.hg_meatpouch_large_open", 28, MEAT)
        }
}

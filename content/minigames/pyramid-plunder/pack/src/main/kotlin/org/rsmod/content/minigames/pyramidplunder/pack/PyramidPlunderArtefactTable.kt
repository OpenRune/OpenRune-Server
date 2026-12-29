package org.rsmod.content.minigames.pyramidplunder.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * What an artefact is worth to Simon Templeton, and how many artefacts of the same material the
 * guardian mummy wants for recharging the pharaoh's sceptre.
 */
object PyramidPlunderArtefactTable {
    const val COL_OBJ = 0
    const val COL_PRICE = 1
    const val COL_MATERIAL = 2
    const val COL_RECHARGE_COUNT = 3

    fun artefacts(): DBTable =
        dbTable("dbtable.pyramid_plunder_artefact", serverOnly = true) {
            column("obj", COL_OBJ, VarType.OBJ)
            column("price", COL_PRICE, VarType.INT)
            column("material", COL_MATERIAL, VarType.STRING)
            column("recharge_count", COL_RECHARGE_COUNT, VarType.INT)

            fun artefact(row: String, obj: String, price: Int, material: String, count: Int) =
                row(row) {
                    columnRSCM(COL_OBJ, obj)
                    column(COL_PRICE, price)
                    column(COL_MATERIAL, material)
                    column(COL_RECHARGE_COUNT, count)
                }

            fun pottery(row: String, obj: String, price: Int) =
                artefact(row, obj, price, "pottery or ivory", count = 24)

            fun stone(row: String, obj: String, price: Int) =
                artefact(row, obj, price, "stone", count = 12)

            fun gold(row: String, obj: String, price: Int) =
                artefact(row, obj, price, "gold", count = 6)

            pottery("dbrow.pyramid_plunder_ivory_comb", "obj.ntk_ivory_comb", 50)
            pottery("dbrow.pyramid_plunder_scarab_pottery", "obj.ntk_scarab_pottery", 75)
            pottery("dbrow.pyramid_plunder_statuette_pottery", "obj.ntk_statuette_pottery", 100)
            stone("dbrow.pyramid_plunder_seal_stone", "obj.ntk_seal_stone", 150)
            stone("dbrow.pyramid_plunder_scarab_stone", "obj.ntk_scarab_stone", 175)
            stone("dbrow.pyramid_plunder_statuette_stone", "obj.ntk_statuette_stone", 200)
            gold("dbrow.pyramid_plunder_seal_gold", "obj.ntk_seal_gold", 750)
            gold("dbrow.pyramid_plunder_scarab_gold", "obj.ntk_scarab_gold", 1000)
            gold("dbrow.pyramid_plunder_statuette_gold", "obj.ntk_statuette_gold", 1250)
        }
}

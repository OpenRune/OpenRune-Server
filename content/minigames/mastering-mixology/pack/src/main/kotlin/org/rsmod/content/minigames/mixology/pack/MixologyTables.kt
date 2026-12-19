package org.rsmod.content.minigames.mixology.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object MixologyTables {
    const val POTION_UNFINISHED = 0
    const val POTION_INDEX = 1
    const val POTION_MOX = 2
    const val POTION_AGA = 3
    const val POTION_LYE = 4
    const val POTION_XP = 5
    const val POTION_RESIN_MOX = 6
    const val POTION_RESIN_AGA = 7
    const val POTION_RESIN_LYE = 8

    fun potions() =
        dbTable("dbtable.mm_potion", serverOnly = true) {
            column("unfinished", POTION_UNFINISHED, VarType.OBJ)
            column("index", POTION_INDEX, VarType.INT)
            column("mox", POTION_MOX, VarType.INT)
            column("aga", POTION_AGA, VarType.INT)
            column("lye", POTION_LYE, VarType.INT)
            column("xp", POTION_XP, VarType.INT)
            column("resin_mox", POTION_RESIN_MOX, VarType.INT)
            column("resin_aga", POTION_RESIN_AGA, VarType.INT)
            column("resin_lye", POTION_RESIN_LYE, VarType.INT)

            fun potion(
                row: String,
                unfinished: String,
                index: Int,
                mox: Int,
                aga: Int,
                lye: Int,
                xp: Int,
                resinMox: Int,
                resinAga: Int,
                resinLye: Int,
            ) {
                row(row) {
                    columnRSCM(POTION_UNFINISHED, unfinished)
                    column(POTION_INDEX, index)
                    column(POTION_MOX, mox)
                    column(POTION_AGA, aga)
                    column(POTION_LYE, lye)
                    column(POTION_XP, xp)
                    column(POTION_RESIN_MOX, resinMox)
                    column(POTION_RESIN_AGA, resinAga)
                    column(POTION_RESIN_LYE, resinLye)
                }
            }

            potion("dbrow.mm_potion_mmm", "obj.mm_potion_mmm_unfinished", 1, 3, 0, 0, 190, 20, 0, 0)
            potion("dbrow.mm_potion_mma", "obj.mm_potion_mma_unfinished", 2, 2, 1, 0, 215, 20, 10, 0)
            potion("dbrow.mm_potion_mml", "obj.mm_potion_mml_unfinished", 3, 2, 0, 1, 240, 20, 0, 10)
            potion("dbrow.mm_potion_aaa", "obj.mm_potion_aaa_unfinished", 4, 0, 3, 0, 190, 0, 20, 0)
            potion("dbrow.mm_potion_aam", "obj.mm_potion_aam_unfinished", 5, 1, 2, 0, 265, 10, 20, 0)
            potion("dbrow.mm_potion_aal", "obj.mm_potion_aal_unfinished", 6, 0, 2, 1, 290, 0, 20, 10)
            potion("dbrow.mm_potion_lll", "obj.mm_potion_lll_unfinished", 7, 0, 0, 3, 190, 0, 0, 20)
            potion("dbrow.mm_potion_llm", "obj.mm_potion_llm_unfinished", 8, 1, 0, 2, 315, 10, 0, 20)
            potion("dbrow.mm_potion_lla", "obj.mm_potion_lla_unfinished", 9, 0, 1, 2, 340, 0, 10, 20)
            potion("dbrow.mm_potion_mal", "obj.mm_potion_mal_unfinished", 10, 1, 1, 1, 365, 20, 20, 20)
        }
}

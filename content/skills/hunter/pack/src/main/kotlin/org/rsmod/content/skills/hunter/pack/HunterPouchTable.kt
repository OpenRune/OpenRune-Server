package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterPouchTable {
    const val NOUN = 0
    const val PLURAL = 1
    const val INV = 2
    const val SIZES = 3
    const val EMPTIES_NEAR_BANK = 4
    const val REFUSING_BANKERS = 5

    private fun sizes(vararg sizes: Triple<String, String, Int>): List<Int> =
        sizes.flatMap { (closed, open, capacity) ->
            listOf(ConstantProvider.getMapping(closed), ConstantProvider.getMapping(open), capacity)
        }

    fun pouches() =
        dbTable("dbtable.hunter_pouches", serverOnly = true) {
            column("noun", NOUN, VarType.STRING)
            column("plural", PLURAL, VarType.STRING)
            column("inv", INV, VarType.INV)
            column("sizes", SIZES, VarType.OBJ, VarType.OBJ, VarType.INT)
            column("empties_near_bank", EMPTIES_NEAR_BANK, VarType.BOOLEAN)
            column("refusing_bankers", REFUSING_BANKERS, VarType.NPC)

            row("dbrow.hunter_pouch_fur") {
                column(NOUN, "fur")
                column(PLURAL, "furs")
                columnRSCM(INV, "inv.hunter_fur_pouch")
                column(
                    SIZES,
                    sizes(
                        Triple("obj.hg_furpouch_small", "obj.hg_furpouch_small_open", 14),
                        Triple("obj.hg_furpouch_med", "obj.hg_furpouch_med_open", 21),
                        Triple("obj.hg_furpouch_large", "obj.hg_furpouch_large_open", 28),
                    ),
                )
                column(EMPTIES_NEAR_BANK, false)
            }
            row("dbrow.hunter_pouch_meat") {
                column(NOUN, "meat")
                column(PLURAL, "meats")
                columnRSCM(INV, "inv.hunter_meat_pouch")
                column(
                    SIZES,
                    sizes(
                        Triple("obj.hg_meatpouch_small", "obj.hg_meatpouch_small_open", 14),
                        Triple("obj.hg_meatpouch_large", "obj.hg_meatpouch_large_open", 28),
                    ),
                )
                column(EMPTIES_NEAR_BANK, true)
                columnRSCM(REFUSING_BANKERS, "npc.roguesden_banker", "npc.lotr_banker")
            }
        }
}

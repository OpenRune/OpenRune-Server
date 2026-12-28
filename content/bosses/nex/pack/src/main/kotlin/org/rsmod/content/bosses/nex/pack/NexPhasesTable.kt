package org.rsmod.content.bosses.nex.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object NexPhasesTable {

    const val KEY = 0
    const val ORDINAL = 1
    const val CALL_PER_MILLE = 2
    const val FLOOR_PER_MILLE = 3
    const val PHASE_LINE = 4
    const val CALL_LINE = 5
    const val MAGE = 6

    fun phases() =
        dbTable("dbtable.nex_phases", serverOnly = true) {
            column("key", KEY, VarType.STRING)
            column("ordinal", ORDINAL, VarType.INT)
            column("call_per_mille", CALL_PER_MILLE, VarType.INT)
            column("floor_per_mille", FLOOR_PER_MILLE, VarType.INT)
            column("phase_line", PHASE_LINE, VarType.STRING)
            column("call_line", CALL_LINE, VarType.STRING)
            column("mage", MAGE, VarType.NPC)

            row("dbrow.nex_phase_smoke") {
                column(KEY, "smoke")
                column(ORDINAL, 0)
                column(CALL_PER_MILLE, 800)
                column(FLOOR_PER_MILLE, 750)
                column(PHASE_LINE, "Fill my soul with smoke!")
                column(CALL_LINE, "Fumus, don't fail me!")
                columnRSCM(MAGE, "npc.nex_smokemage")
            }
            row("dbrow.nex_phase_shadow") {
                column(KEY, "shadow")
                column(ORDINAL, 1)
                column(CALL_PER_MILLE, 600)
                column(FLOOR_PER_MILLE, 550)
                column(PHASE_LINE, "Darken my shadow!")
                column(CALL_LINE, "Umbra, don't fail me!")
                columnRSCM(MAGE, "npc.nex_shadowmage")
            }
            row("dbrow.nex_phase_blood") {
                column(KEY, "blood")
                column(ORDINAL, 2)
                column(CALL_PER_MILLE, 400)
                column(FLOOR_PER_MILLE, 350)
                column(PHASE_LINE, "Flood my lungs with blood!")
                column(CALL_LINE, "Cruor, don't fail me!")
                columnRSCM(MAGE, "npc.nex_bloodmage")
            }
            row("dbrow.nex_phase_ice") {
                column(KEY, "ice")
                column(ORDINAL, 3)
                column(CALL_PER_MILLE, 200)
                column(FLOOR_PER_MILLE, 150)
                column(PHASE_LINE, "Infuse me with the power of ice!")
                column(CALL_LINE, "Glacies, don't fail me!")
                columnRSCM(MAGE, "npc.nex_icemage")
            }
            row("dbrow.nex_phase_zaros") {
                column(KEY, "zaros")
                column(ORDINAL, 4)
                column(CALL_PER_MILLE, 0)
                column(FLOOR_PER_MILLE, 0)
                column(PHASE_LINE, "NOW, THE POWER OF ZAROS!")
                column(CALL_LINE, "")
            }
        }
}

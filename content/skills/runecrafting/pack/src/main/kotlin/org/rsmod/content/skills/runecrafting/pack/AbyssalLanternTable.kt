package org.rsmod.content.skills.runecrafting.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object AbyssalLanternTable {
    private const val LANTERN = 0
    private const val LOGS = 1
    private const val SHORTAGE = 2
    private const val FLASH = 3
    private const val TALISMAN = 4
    private const val ENERGY = 5
    private const val RUNES = 6
    private const val BLOOD_RUNES = 7
    private const val KEEPS_POUCHES = 8
    private const val INSPECT = 9

    private const val HELPING = "When helping the Guardians of the Rift, the fire produced from this lantern"
    private const val MORE_TALISMANS = "$HELPING increases your chance of finding portal talismans by"
    private const val MORE_ENERGY = "$HELPING increases your elemental and catalytic energy gained by"
    private const val MORE_RUNES = "The fire produced from this lantern increases the amount of"

    /** [TALISMAN] to [BLOOD_RUNES] are percentages. */
    fun lanterns() =
        dbTable("dbtable.abyssal_lantern", serverOnly = true) {
            column("lantern", LANTERN, VarType.OBJ)
            column("logs", LOGS, VarType.OBJ)
            column("shortage", SHORTAGE, VarType.STRING)
            column("flash", FLASH, VarType.SPOTANIM)
            column("talisman", TALISMAN, VarType.INT)
            column("energy", ENERGY, VarType.INT)
            column("runes", RUNES, VarType.INT)
            column("blood_runes", BLOOD_RUNES, VarType.INT)
            column("keeps_pouches", KEEPS_POUCHES, VarType.BOOLEAN)
            column("inspect", INSPECT, VarType.STRING)

            fun lantern(
                row: String,
                lantern: String,
                logs: String,
                shortage: String,
                flash: String,
                inspect: String,
                talisman: Int = 0,
                energy: Int = 0,
                runes: Int = 0,
                bloodRunes: Int = 0,
                keepsPouches: Boolean = false,
            ) {
                row(row) {
                    columnRSCM(LANTERN, lantern)
                    columnRSCM(LOGS, logs)
                    column(SHORTAGE, shortage)
                    columnRSCM(FLASH, flash)
                    column(TALISMAN, talisman)
                    column(ENERGY, energy)
                    column(RUNES, runes)
                    column(BLOOD_RUNES, bloodRunes)
                    column(KEEPS_POUCHES, keepsPouches)
                    column(INSPECT, inspect)
                }
            }

            lantern(
                "dbrow.abyssal_lantern_normal",
                "obj.abyssal_lantern_normal",
                "obj.logs",
                "logs",
                "spotanim.gotr_abyssal_lantern_normal_spotanim",
                "$MORE_TALISMANS 10%.",
                talisman = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_normal_blue",
                "obj.abyssal_lantern_normal_blue",
                "obj.blue_logs",
                "blue",
                "spotanim.gotr_abyssal_lantern_normal_blue_spotanim",
                "$MORE_TALISMANS 10%.",
                talisman = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_normal_red",
                "obj.abyssal_lantern_normal_red",
                "obj.red_logs",
                "red",
                "spotanim.gotr_abyssal_lantern_normal_red_spotanim",
                "$MORE_TALISMANS 10%.",
                talisman = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_normal_white",
                "obj.abyssal_lantern_normal_white",
                "obj.trail_logs_white",
                "white logs",
                "spotanim.gotr_abyssal_lantern_normal_white_spotanim",
                "$MORE_TALISMANS 10%.",
                talisman = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_normal_purple",
                "obj.abyssal_lantern_normal_purple",
                "obj.trail_logs_purple",
                "purple",
                "spotanim.gotr_abyssal_lantern_normal_purple_spotanim",
                "$MORE_TALISMANS 10%.",
                talisman = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_normal_green",
                "obj.abyssal_lantern_normal_green",
                "obj.green_logs",
                "green",
                "spotanim.gotr_abyssal_lantern_normal_green_spotanim",
                "$MORE_TALISMANS 10%.",
                talisman = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_oak",
                "obj.abyssal_lantern_oak",
                "obj.oak_logs",
                "oak logs",
                "spotanim.gotr_abyssal_lantern_oak_spotanim",
                "$MORE_ENERGY 5%.",
                energy = 5,
            )
            lantern(
                "dbrow.abyssal_lantern_willow",
                "obj.abyssal_lantern_willow",
                "obj.willow_logs",
                "willow logs",
                "spotanim.gotr_abyssal_lantern_willow_spotanim",
                "$MORE_RUNES runes you craft by 5%.",
                runes = 5,
            )
            lantern(
                "dbrow.abyssal_lantern_maple",
                "obj.abyssal_lantern_maple",
                "obj.maple_logs",
                "maple logs",
                "spotanim.gotr_abyssal_lantern_maple_spotanim",
                "$MORE_TALISMANS 20%.",
                talisman = 20,
            )
            lantern(
                "dbrow.abyssal_lantern_yew",
                "obj.abyssal_lantern_yew",
                "obj.yew_logs",
                "yew logs",
                "spotanim.gotr_abyssal_lantern_yew_spotanim",
                "$MORE_ENERGY 10%.",
                energy = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_blisterwood",
                "obj.abyssal_lantern_blisterwood",
                "obj.blisterwood_logs",
                "blisterwood logs",
                "spotanim.gotr_abyssal_lantern_blisterwood_spotanim",
                "$MORE_RUNES blood runes you craft by 20%.",
                bloodRunes = 20,
            )
            lantern(
                "dbrow.abyssal_lantern_magic",
                "obj.abyssal_lantern_magic",
                "obj.magic_logs",
                "magic logs",
                "spotanim.gotr_abyssal_lantern_magic_spotanim",
                "$MORE_RUNES runes you craft by 10%.",
                runes = 10,
            )
            lantern(
                "dbrow.abyssal_lantern_redwood",
                "obj.abyssal_lantern_redwood",
                "obj.redwood_logs",
                "redwood logs",
                "spotanim.gotr_abyssal_lantern_redwood_spotanim",
                "The fire from this lantern increases your elemental and catalytic energy gained " +
                    "by 5% (When helping the Guardians of the Rift), increases your runes " +
                    "crafted by 5% and your pouches will no longer degrade.",
                energy = 5,
                runes = 5,
                keepsPouches = true,
            )
        }
}

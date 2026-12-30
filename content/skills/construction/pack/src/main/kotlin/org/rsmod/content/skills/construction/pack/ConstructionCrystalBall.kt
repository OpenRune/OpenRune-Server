package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** The staves a crystal ball attunes, in the order air, water, earth and fire. */
object ConstructionCrystalBall {
    const val BALL = 0
    const val STAVES = 1
    const val RUNES = 2

    fun table() = dbTable("dbtable.construction_crystal_ball", serverOnly = true) {
        column("ball", BALL, VarType.LOC)
        column("staves", STAVES, VarType.OBJ)
        column("runes", RUNES, VarType.INT)

        row("dbrow.construction_crystal_ball_basic") {
            columnRSCM(BALL, "loc.poh_crystalball_1")
            columnRSCM(
                STAVES,
                "obj.staff_of_air",
                "obj.staff_of_water",
                "obj.staff_of_earth",
                "obj.staff_of_fire",
            )
            column(RUNES, 0)
        }

        row("dbrow.construction_crystal_ball_battle") {
            columnRSCM(BALL, "loc.poh_crystalball_2")
            columnRSCM(
                STAVES,
                "obj.air_battlestaff",
                "obj.water_battlestaff",
                "obj.earth_battlestaff",
                "obj.fire_battlestaff",
            )
            column(RUNES, 100)
        }

        row("dbrow.construction_crystal_ball_mystic") {
            columnRSCM(BALL, "loc.poh_crystalball_3")
            columnRSCM(
                STAVES,
                "obj.mystic_air_staff",
                "obj.mystic_water_staff",
                "obj.mystic_earth_staff",
                "obj.mystic_fire_staff",
            )
            column(RUNES, 1000)
        }
    }
}

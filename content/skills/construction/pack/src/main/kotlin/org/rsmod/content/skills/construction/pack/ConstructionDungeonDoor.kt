package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionDungeonDoor {
    const val CLOSED_L = 0
    const val CLOSED_R = 1
    const val OPEN_L = 2
    const val OPEN_R = 3
    const val EXPERIENCE = 4
    const val PICK_LOW = 5
    const val PICK_HIGH = 6
    const val LOCKPICK_LOW = 7
    const val LOCKPICK_HIGH = 8
    const val FORCE_LOW = 9
    const val FORCE_HIGH = 10

    fun table() = dbTable("dbtable.construction_dungeon_door", serverOnly = true) {
        column("closed_l", CLOSED_L, VarType.LOC)
        column("closed_r", CLOSED_R, VarType.LOC)
        column("open_l", OPEN_L, VarType.LOC)
        column("open_r", OPEN_R, VarType.LOC)
        column("experience", EXPERIENCE, VarType.INT)
        column("pick_low", PICK_LOW, VarType.INT)
        column("pick_high", PICK_HIGH, VarType.INT)
        column("lockpick_low", LOCKPICK_LOW, VarType.INT)
        column("lockpick_high", LOCKPICK_HIGH, VarType.INT)
        column("force_low", FORCE_LOW, VarType.INT)
        column("force_high", FORCE_HIGH, VarType.INT)

        row("dbrow.construction_dungeon_door_oak") {
            columnRSCM(CLOSED_L, "loc.poh_dungeon_ldoor_oak")
            columnRSCM(CLOSED_R, "loc.poh_dungeon_rdoor_oak")
            columnRSCM(OPEN_L, "loc.poh_dungeon_ldoor_oak_open")
            columnRSCM(OPEN_R, "loc.poh_dungeon_rdoor_oak_open")
            column(EXPERIENCE, 10)
            column(PICK_LOW, 10)
            column(PICK_HIGH, 250)
            column(LOCKPICK_LOW, 60)
            column(LOCKPICK_HIGH, 250)
            column(FORCE_LOW, 10)
            column(FORCE_HIGH, 250)
        }
        row("dbrow.construction_dungeon_door_steel") {
            columnRSCM(CLOSED_L, "loc.poh_dungeon_ldoor_steel")
            columnRSCM(CLOSED_R, "loc.poh_dungeon_rdoor_steel")
            columnRSCM(OPEN_L, "loc.poh_dungeon_ldoor_steel_open")
            columnRSCM(OPEN_R, "loc.poh_dungeon_rdoor_steel_open")
            column(EXPERIENCE, 15)
            column(PICK_LOW, 5)
            column(PICK_HIGH, 125)
            column(LOCKPICK_LOW, 55)
            column(LOCKPICK_HIGH, 125)
            column(FORCE_LOW, 5)
            column(FORCE_HIGH, 125)
        }
        row("dbrow.construction_dungeon_door_marble") {
            columnRSCM(CLOSED_L, "loc.poh_dungeon_ldoor_marble")
            columnRSCM(CLOSED_R, "loc.poh_dungeon_rdoor_marble")
            columnRSCM(OPEN_L, "loc.poh_dungeon_ldoor_marble_open")
            columnRSCM(OPEN_R, "loc.poh_dungeon_rdoor_marble_open")
            column(EXPERIENCE, 20)
            column(PICK_LOW, 2)
            column(PICK_HIGH, 50)
            column(LOCKPICK_LOW, 52)
            column(LOCKPICK_HIGH, 50)
            column(FORCE_LOW, 2)
            column(FORCE_HIGH, 50)
        }
    }
}

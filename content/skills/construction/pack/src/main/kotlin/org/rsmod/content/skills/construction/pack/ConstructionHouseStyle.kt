package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionHouseStyle {
    const val STYLE_ID = 0
    const val WINDOW = 1
    const val WALL = 2
    const val DOOR_CLOSED_L = 3
    const val DOOR_CLOSED_R = 4
    const val DOOR_OPEN_L = 5
    const val DOOR_OPEN_R = 6
    const val LEVEL_REQ = 7
    const val COST = 8

    fun table() = dbTable("dbtable.construction_house_style", serverOnly = true) {
        column("style_id", STYLE_ID, VarType.INT)
        column("window", WINDOW, VarType.LOC)
        column("wall", WALL, VarType.LOC)
        column("door_closed_l", DOOR_CLOSED_L, VarType.LOC)
        column("door_closed_r", DOOR_CLOSED_R, VarType.LOC)
        column("door_open_l", DOOR_OPEN_L, VarType.LOC)
        column("door_open_r", DOOR_OPEN_R, VarType.LOC)
        column("level_req", LEVEL_REQ, VarType.INT)
        column("cost", COST, VarType.INT)

        row("dbrow.construction_house_style_0") {
            column(STYLE_ID, 0)
            columnRSCM(WINDOW, "loc.poh_rimmington_window_shutters")
            columnRSCM(WALL, "loc.village_wall")
            column(LEVEL_REQ, 1)
            column(COST, 5000)
        }
        row("dbrow.construction_house_style_1") {
            column(STYLE_ID, 1)
            columnRSCM(WINDOW, "loc.poh_lumbridge_window_shutters")
            columnRSCM(WALL, "loc.brickwall")
            column(LEVEL_REQ, 10)
            column(COST, 5000)
        }
        row("dbrow.construction_house_style_2") {
            column(STYLE_ID, 2)
            columnRSCM(WINDOW, "loc.poh_pollnivneach_window_shutters")
            columnRSCM(WALL, "loc.desertwall")
            column(LEVEL_REQ, 20)
            column(COST, 7500)
        }
        row("dbrow.construction_house_style_3") {
            column(STYLE_ID, 3)
            columnRSCM(WINDOW, "loc.poh_rellekka_window_shutters")
            columnRSCM(WALL, "loc.viking_longhall_wall_inner")
            columnRSCM(DOOR_CLOSED_L, "loc.rellekka_poh_doubledoorl")
            columnRSCM(DOOR_CLOSED_R, "loc.rellekka_poh_doubledoor")
            columnRSCM(DOOR_OPEN_L, "loc.rellekka_poh_doubledoorl_open")
            columnRSCM(DOOR_OPEN_R, "loc.rellekka_poh_doubledoor_open")
            column(LEVEL_REQ, 30)
            column(COST, 10000)
        }
        row("dbrow.construction_house_style_4") {
            column(STYLE_ID, 4)
            columnRSCM(WINDOW, "loc.poh_brimhaven_window_shutters")
            columnRSCM(WALL, "loc.poh_timberwall")
            column(LEVEL_REQ, 40)
            column(COST, 15000)
        }
        row("dbrow.construction_house_style_5") {
            column(STYLE_ID, 5)
            columnRSCM(WINDOW, "loc.poh_yanille_window_shutters")
            columnRSCM(WALL, "loc.yanille_poh_wall")
            columnRSCM(DOOR_CLOSED_L, "loc.yanille_poh_double_doorl")
            columnRSCM(DOOR_CLOSED_R, "loc.yanille_poh_double_door")
            columnRSCM(DOOR_OPEN_L, "loc.yanille_poh_double_doorl_open")
            columnRSCM(DOOR_OPEN_R, "loc.yanille_poh_double_door_open")
            column(LEVEL_REQ, 50)
            column(COST, 25000)
        }
        row("dbrow.construction_house_style_6") {
            column(STYLE_ID, 6)
            columnRSCM(WINDOW, "loc.poh_deathly_window_shutters")
            columnRSCM(WALL, "loc.deathly_poh_wall")
            columnRSCM(DOOR_CLOSED_L, "loc.deathly_poh_double_doorl")
            columnRSCM(DOOR_CLOSED_R, "loc.deathly_poh_double_door")
            columnRSCM(DOOR_OPEN_L, "loc.deathly_poh_double_doorl_open")
            columnRSCM(DOOR_OPEN_R, "loc.deathly_poh_double_door_open")
            column(LEVEL_REQ, 1)
            column(COST, 35000)
        }
        row("dbrow.construction_house_style_7") {
            column(STYLE_ID, 7)
            columnRSCM(WINDOW, "loc.twisted_poh_wall_window_inner")
            columnRSCM(WALL, "loc.twisted_poh_wall_window_inner")
            columnRSCM(DOOR_CLOSED_L, "loc.twisted_poh_doubledoorl")
            columnRSCM(DOOR_CLOSED_R, "loc.twisted_poh_doubledoor")
            columnRSCM(DOOR_OPEN_L, "loc.twisted_poh_doubledoorl_open")
            columnRSCM(DOOR_OPEN_R, "loc.twisted_poh_doubledoor_open")
            column(LEVEL_REQ, 1)
            column(COST, 0)
        }
        row("dbrow.construction_house_style_8") {
            column(STYLE_ID, 8)
            columnRSCM(WINDOW, "loc.hosidius_poh_wall_window")
            columnRSCM(WALL, "loc.hosidius_poh_wall_window")
            columnRSCM(DOOR_CLOSED_L, "loc.hosidius_poh_doubledoorl")
            columnRSCM(DOOR_CLOSED_R, "loc.hosidius_poh_doubledoor")
            columnRSCM(DOOR_OPEN_L, "loc.hosidius_poh_doubledoorl_open")
            columnRSCM(DOOR_OPEN_R, "loc.hosidius_poh_doubledoor_open")
            column(LEVEL_REQ, 1)
            column(COST, 5000)
        }
        row("dbrow.construction_house_style_9") {
            column(STYLE_ID, 9)
            columnRSCM(WINDOW, "loc.xmas2020_poh_wall_window")
            columnRSCM(WALL, "loc.xmas2020_poh_wall_window")
            columnRSCM(DOOR_CLOSED_L, "loc.xmas2020_poh_doubledoorl")
            columnRSCM(DOOR_CLOSED_R, "loc.xmas2020_poh_doubledoor")
            columnRSCM(DOOR_OPEN_L, "loc.xmas2020_poh_doubledoorl_open")
            columnRSCM(DOOR_OPEN_R, "loc.xmas2020_poh_doubledoor_open")
            column(LEVEL_REQ, 1)
            column(COST, 35000)
        }
        row("dbrow.construction_house_style_10") {
            column(STYLE_ID, 10)
            columnRSCM(WINDOW, "loc.civitas_poh_wall_window")
            columnRSCM(WALL, "loc.civitas_poh_wall_window")
            columnRSCM(DOOR_CLOSED_L, "loc.civitas_poh_door_l")
            columnRSCM(DOOR_CLOSED_R, "loc.civitas_poh_door_r")
            columnRSCM(DOOR_OPEN_L, "loc.civitas_poh_door_l_open")
            columnRSCM(DOOR_OPEN_R, "loc.civitas_poh_door_r_open")
            column(LEVEL_REQ, 70)
            column(COST, 35000)
        }
        row("dbrow.construction_house_style_11") {
            column(STYLE_ID, 11)
            columnRSCM(WINDOW, "loc.canifis_poh_wall_window_inner")
            columnRSCM(WALL, "loc.canifis_poh_wall_window_inner")
            columnRSCM(DOOR_CLOSED_L, "loc.canifis_poh_doubledoorl")
            columnRSCM(DOOR_CLOSED_R, "loc.canifis_poh_doubledoor")
            columnRSCM(DOOR_OPEN_L, "loc.canifis_poh_doubledoorl_open")
            columnRSCM(DOOR_OPEN_R, "loc.canifis_poh_doubledoor_open")
            column(LEVEL_REQ, 60)
            column(COST, 10000)
        }
    }
}

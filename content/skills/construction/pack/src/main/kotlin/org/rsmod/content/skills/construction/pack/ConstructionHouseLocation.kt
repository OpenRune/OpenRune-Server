package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionHouseLocation {
    const val LOCATION_ID = 0
    const val COST = 1
    const val MENU_ORDER = 2
    const val LEVEL = 3
    const val PORTAL = 4
    const val QUEST = 5
    const val VISITED_VARBIT = 6

    fun table() = dbTable("dbtable.construction_house_location", serverOnly = true) {
        column("location_id", LOCATION_ID, VarType.INT)
        column("cost", COST, VarType.INT)
        column("menu_order", MENU_ORDER, VarType.INT)
        column("level", LEVEL, VarType.INT)
        column("portal", PORTAL, VarType.LOC)
        column("quest", QUEST, VarType.STRING)
        column("visited_varbit", VISITED_VARBIT, VarType.INT)

        row("dbrow.construction_house_location_rimmington") {
            column(LOCATION_ID, 1)
            column(COST, 5_000)
            column(MENU_ORDER, 0)
            column(LEVEL, 1)
            columnRSCM(PORTAL, "loc.poh_rimmington_portal")
        }
        row("dbrow.construction_house_location_taverley") {
            column(LOCATION_ID, 2)
            column(COST, 5_000)
            column(MENU_ORDER, 1)
            column(LEVEL, 10)
            columnRSCM(PORTAL, "loc.poh_taverly_portal")
        }
        row("dbrow.construction_house_location_pollnivneach") {
            column(LOCATION_ID, 3)
            column(COST, 7_500)
            column(MENU_ORDER, 2)
            column(LEVEL, 20)
            columnRSCM(PORTAL, "loc.poh_pollnivneach_portal")
        }
        row("dbrow.construction_house_location_hosidius") {
            column(LOCATION_ID, 8)
            column(COST, 8_750)
            column(MENU_ORDER, 3)
            column(LEVEL, 25)
            columnRSCM(PORTAL, "loc.poh_kourend_portal")
            columnRSCM(VISITED_VARBIT, "varbit.zeah_playerhasvisited")
        }
        row("dbrow.construction_house_location_rellekka") {
            column(LOCATION_ID, 4)
            column(COST, 10_000)
            column(MENU_ORDER, 4)
            column(LEVEL, 30)
            columnRSCM(PORTAL, "loc.poh_rellekka_portal")
        }
        row("dbrow.construction_house_location_aldarin") {
            column(LOCATION_ID, 13)
            column(COST, 12_500)
            column(MENU_ORDER, 5)
            column(LEVEL, 35)
            columnRSCM(PORTAL, "loc.poh_aldarin_portal")
            columnRSCM(VISITED_VARBIT, "varbit.varlamore_visited")
        }
        row("dbrow.construction_house_location_brimhaven") {
            column(LOCATION_ID, 5)
            column(COST, 15_000)
            column(MENU_ORDER, 6)
            column(LEVEL, 40)
            columnRSCM(PORTAL, "loc.poh_brimhaven_portal")
        }
        row("dbrow.construction_house_location_yanille") {
            column(LOCATION_ID, 6)
            column(COST, 25_000)
            column(MENU_ORDER, 7)
            column(LEVEL, 50)
            columnRSCM(PORTAL, "loc.poh_yanille_portal")
        }
        row("dbrow.construction_house_location_prifddinas") {
            column(LOCATION_ID, 9)
            column(COST, 50_000)
            column(MENU_ORDER, 8)
            column(LEVEL, 70)
            columnRSCM(PORTAL, "loc.poh_prifddinas_portal")
            column(QUEST, "quest_songoftheelves")
        }
    }
}

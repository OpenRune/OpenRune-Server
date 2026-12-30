package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionServant {
    const val NAME = 0
    const val NPC = 1
    const val LEVEL = 2
    const val HIRE_COST = 3
    const val WAGE = 4
    const val CAPACITY = 5
    const val TRIP_TICKS = 6
    const val SAWMILL = 7

    fun table() = dbTable("dbtable.construction_servant", serverOnly = true) {
        column("name", NAME, VarType.STRING)
        column("npc", NPC, VarType.NPC)
        column("level", LEVEL, VarType.INT)
        column("hire_cost", HIRE_COST, VarType.INT)
        column("wage", WAGE, VarType.INT)
        column("capacity", CAPACITY, VarType.INT)
        column("trip_ticks", TRIP_TICKS, VarType.INT)
        column("sawmill", SAWMILL, VarType.BOOLEAN)

        row("dbrow.construction_servant_rick") {
            column(NAME, "Rick")
            columnRSCM(NPC, "npc.poh_servant_dogsbody")
            column(LEVEL, 20)
            column(HIRE_COST, 500)
            column(WAGE, 63)
            column(CAPACITY, 6)
            column(TRIP_TICKS, 100)
            column(SAWMILL, false)
        }

        row("dbrow.construction_servant_maid") {
            column(NAME, "Maid")
            columnRSCM(NPC, "npc.poh_servant_waiter_woman")
            column(LEVEL, 25)
            column(HIRE_COST, 1000)
            column(WAGE, 125)
            column(CAPACITY, 10)
            column(TRIP_TICKS, 50)
            column(SAWMILL, false)
        }

        row("dbrow.construction_servant_cook") {
            column(NAME, "Cook")
            columnRSCM(NPC, "npc.poh_servant_cook_woman")
            column(LEVEL, 30)
            column(HIRE_COST, 3000)
            column(WAGE, 375)
            column(CAPACITY, 16)
            column(TRIP_TICKS, 28)
            column(SAWMILL, true)
        }

        row("dbrow.construction_servant_butler") {
            column(NAME, "Butler")
            columnRSCM(NPC, "npc.poh_servant_maitre_d_man")
            column(LEVEL, 40)
            column(HIRE_COST, 5000)
            column(WAGE, 625)
            column(CAPACITY, 20)
            column(TRIP_TICKS, 20)
            column(SAWMILL, true)
        }

        row("dbrow.construction_servant_demon_butler") {
            column(NAME, "Demon Butler")
            columnRSCM(NPC, "npc.poh_servant_demon")
            column(LEVEL, 50)
            column(HIRE_COST, 10000)
            column(WAGE, 1250)
            column(CAPACITY, 26)
            column(TRIP_TICKS, 12)
            column(SAWMILL, true)
        }
    }
}

package org.rsmod.content.minigames.stealingartefacts.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object StealingArtefactsHousesTable {
    private const val TASK = 0
    private const val DRAWERS = 1
    private const val LOCATION = 2

    fun houses() =
        dbTable("dbtable.stealing_artefacts_houses", serverOnly = true) {
            column("task", TASK, VarType.INT)
            column("drawers", DRAWERS, VarType.LOC)
            column("location", LOCATION, VarType.STRING)

            fun house(row: String, task: Int, drawers: String, location: String) {
                row(row) {
                    column(TASK, task)
                    columnRSCM(DRAWERS, drawers)
                    column(LOCATION, location)
                }
            }

            // The tasks are numbered as in the RuneLite plugin pajlads/StealingArtefacts.
            // UNVERIFIED: the locations, the wiki only quotes the western house.
            house(
                "dbrow.stealing_artefacts_north",
                task = 1,
                drawers = "loc.piscarilius_burglary_drawers_n",
                location = "northern",
            )
            house(
                "dbrow.stealing_artefacts_south_east",
                task = 2,
                drawers = "loc.piscarilius_burglary_drawers_se",
                location = "south-eastern",
            )
            house(
                "dbrow.stealing_artefacts_south",
                task = 3,
                drawers = "loc.piscarilius_burglary_drawers_s",
                location = "southern",
            )
            house(
                "dbrow.stealing_artefacts_south_west",
                task = 4,
                drawers = "loc.piscarilius_burglary_drawers_sw",
                location = "south-western",
            )
            house(
                "dbrow.stealing_artefacts_west",
                task = 5,
                drawers = "loc.piscarilius_burglary_drawers_w",
                location = "western",
            )
            house(
                "dbrow.stealing_artefacts_north_west",
                task = 6,
                drawers = "loc.piscarilius_burglary_drawers_nw",
                location = "north-western",
            )
        }
}

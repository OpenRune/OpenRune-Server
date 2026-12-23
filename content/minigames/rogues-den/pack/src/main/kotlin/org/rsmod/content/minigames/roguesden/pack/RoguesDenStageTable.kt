package org.rsmod.content.minigames.roguesden.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/**
 * How much experience a spent level is worth in each part of the maze, in tenths. The first row
 * that holds the player counts; everywhere else a level is worth 0.3.
 *
 * The values come from recorded exits at one spot in each part.
 * UNVERIFIED: where one part ends and the next begins, and the mosaic and grille rooms, which take
 * the last value recorded before them.
 */
object RoguesDenStageTable {
    const val SOUTH_WEST = 0
    const val NORTH_EAST = 1
    const val RATE = 2

    fun stages() =
        dbTable("dbtable.roguesden_stage", serverOnly = true) {
            column("south_west", SOUTH_WEST, VarType.COORDGRID)
            column("north_east", NORTH_EAST, VarType.COORDGRID)
            column("rate", RATE, VarType.INT)

            fun stage(row: String, southWest: CoordGrid, northEast: CoordGrid, rate: Int) {
                row(row) {
                    columnCoord(SOUTH_WEST, southWest)
                    columnCoord(NORTH_EAST, northEast)
                    column(RATE, rate)
                }
            }

            stage(
                "dbrow.roguesden_stage_first_hall",
                CoordGrid(3042, 4992, 1), CoordGrid(3071, 5015, 1), 0,
            )
            stage(
                "dbrow.roguesden_stage_safe_room",
                CoordGrid(3012, 5044, 1), CoordGrid(3030, 5050, 1), 120,
            )
            stage(
                "dbrow.roguesden_stage_guard_room",
                CoordGrid(3001, 5051, 1), CoordGrid(3030, 5076, 1), 110,
            )
            stage(
                "dbrow.roguesden_stage_north_corridor",
                CoordGrid(2985, 5035, 1), CoordGrid(3000, 5081, 1), 100,
            )
            stage(
                "dbrow.roguesden_stage_south_corridor",
                CoordGrid(3001, 5026, 1), CoordGrid(3045, 5043, 1), 72,
            )
            stage(
                "dbrow.roguesden_stage_poison_gas",
                CoordGrid(2944, 5097, 1), CoordGrid(3071, 5119, 1), 18,
            )
            stage(
                "dbrow.roguesden_stage_mosaic",
                CoordGrid(2972, 5077, 1), CoordGrid(3071, 5096, 1), 18,
            )
            stage(
                "dbrow.roguesden_stage_grilles",
                CoordGrid(3031, 5044, 1), CoordGrid(3071, 5076, 1), 18,
            )
        }
}

package org.rsmod.content.other.chompy.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/** Where a bloated toad, or with [JUBBLY] a balloon toad, can be placed. */
object ChompyGroundsTable {
    private const val SOUTH_WEST = 0
    private const val NORTH_EAST = 1
    private const val JUBBLY = 2

    fun grounds() =
        dbTable("dbtable.chompy_grounds", serverOnly = true) {
            column("south_west", SOUTH_WEST, VarType.COORDGRID)
            column("north_east", NORTH_EAST, VarType.COORDGRID)
            column("jubbly", JUBBLY, VarType.BOOLEAN)

            row("dbrow.chompy_grounds_marsh") {
                columnCoord(SOUTH_WEST, CoordGrid(2322, 3029, 0))
                columnCoord(NORTH_EAST, CoordGrid(2434, 3077, 0))
                column(JUBBLY, false)
            }
            row("dbrow.chompy_grounds_feldip_hills") {
                columnCoord(SOUTH_WEST, CoordGrid(2500, 2945, 0))
                columnCoord(NORTH_EAST, CoordGrid(2615, 3005, 0))
                column(JUBBLY, false)
            }
            row("dbrow.chompy_grounds_jubbly_glider") {
                columnCoord(SOUTH_WEST, CoordGrid(2548, 2955, 0))
                columnCoord(NORTH_EAST, CoordGrid(2600, 2995, 0))
                column(JUBBLY, true)
            }
            row("dbrow.chompy_grounds_jubbly_rantz") {
                columnCoord(SOUTH_WEST, CoordGrid(2615, 2965, 0))
                columnCoord(NORTH_EAST, CoordGrid(2650, 2995, 0))
                column(JUBBLY, true)
            }
        }
}

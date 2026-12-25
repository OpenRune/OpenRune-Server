package org.rsmod.content.bosses.cerberus

import org.rsmod.map.CoordGrid

/**
 * The three lairs are the same room built three times, so every tile the fight needs is an offset
 * from her spawn tile.
 */
internal enum class CerberusRoom(val spawn: CoordGrid, val winch: CoordGrid, val caveName: String) {
    North(CoordGrid(1302, 1314, 0), CoordGrid(1307, 1269, 0), "northern"),
    West(CoordGrid(1238, 1250, 0), CoordGrid(1291, 1254, 0), "western"),
    East(CoordGrid(1366, 1250, 0), CoordGrid(1328, 1254, 0), "eastern");

    fun containsVisitor(tile: CoordGrid): Boolean =
        tile.level == spawn.level &&
            tile.x - spawn.x in CHAMBER_X &&
            tile.z - spawn.z in ENTRANCE_Z..CHAMBER_Z.last

    companion object {
        private const val ENTRANCE_Z = -26
        private val CHAMBER_X = -23..21
        private val CHAMBER_Z = -7..24
        private val FLAME_X = 1..3
        private const val FLAME_Z = -8

        fun ofWinch(tile: CoordGrid): CerberusRoom = entries.minBy { it.winch.chebyshevDistance(tile) }

        fun inChamber(spawn: CoordGrid, tile: CoordGrid): Boolean =
            tile.level == spawn.level &&
                tile.x - spawn.x in CHAMBER_X &&
                tile.z - spawn.z in CHAMBER_Z

        fun flameTiles(spawn: CoordGrid): List<CoordGrid> = FLAME_X.map { spawn.translate(it, FLAME_Z) }
    }
}

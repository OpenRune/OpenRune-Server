package org.rsmod.api.bosses.runtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class PushBackTileTest {
    @Test
    fun `slides along the room wall and stays put in the corner`() {
        assertEquals(CoordGrid(2840, 5298), push(CoordGrid(2839, 5299), 1, -1, alongWalls = true))
        assertEquals(CoordGrid(2840, 5296), push(CoordGrid(2839, 5296), 1, -1, alongWalls = true))
        assertEquals(CoordGrid(2842, 5298), push(CoordGrid(2842, 5299), 1, -1, alongWalls = true))
        assertEquals(CoordGrid(2834, 5298), push(CoordGrid(2834, 5299), 0, -1, alongWalls = true))
        assertEquals(CoordGrid(2842, 5296), push(CoordGrid(2842, 5296), 1, -1, alongWalls = true))
    }

    @Test
    fun `stops at the first wall unless told to slide along it`() {
        val start = CoordGrid(2839, 5297)
        assertEquals(CoordGrid(2840, 5296), push(start, 1, -1, tiles = 3))
        assertEquals(CoordGrid(2842, 5296), push(start, 1, -1, tiles = 3, alongWalls = true))
    }

    private fun push(
        start: CoordGrid,
        dx: Int,
        dz: Int,
        tiles: Int = 1,
        alongWalls: Boolean = false,
    ): CoordGrid =
        pushBackTile(start, dx, dz, tiles, alongWalls) { from, x, z ->
            from.x + x in 2824..2842 && from.z + z in 5296..5308
        }
}

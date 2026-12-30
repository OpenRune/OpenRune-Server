package org.rsmod.content.bosses.kreearra

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class BlowBackTileTest {
    private val centre = CoordGrid(2834, 5304, 2)

    @Test
    fun `slides along the room wall and stays put in the corner`() {
        assertEquals(CoordGrid(2840, 5298, 2), push(CoordGrid(2839, 5299, 2)))
        assertEquals(CoordGrid(2840, 5296, 2), push(CoordGrid(2839, 5296, 2)))
        assertEquals(CoordGrid(2842, 5298, 2), push(CoordGrid(2842, 5299, 2)))
        assertEquals(CoordGrid(2834, 5298, 2), push(CoordGrid(2834, 5299, 2)))
        assertNull(push(CoordGrid(2842, 5296, 2)))
    }

    private fun push(from: CoordGrid): CoordGrid? =
        blowBackTile(from, centre) { dx, dz ->
            from.x + dx in 2824..2842 && from.z + dz in 5296..5308
        }
}

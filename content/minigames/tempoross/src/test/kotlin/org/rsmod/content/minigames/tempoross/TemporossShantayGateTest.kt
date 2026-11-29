package org.rsmod.content.minigames.tempoross

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.content.minigames.tempoross.scripts.shantayGateCrossing
import org.rsmod.map.CoordGrid

class TemporossShantayGateTest {
    @Test
    fun `south gate crosses north to south from the ruins side`() {
        val gate = CoordGrid(3166, 2817, 0)
        val north = CoordGrid(3167, 2816, 0)

        val crossing = shantayGateCrossing(north, gate, width = 4, length = 2)

        assertTrue(crossing.enteringDesert)
        assertEquals(CoordGrid(3167, 2818, 0), crossing.edge)
        assertEquals(CoordGrid(3167, 2819, 0), crossing.dest)
    }

    @Test
    fun `south gate keeps the other middle lane`() {
        val gate = CoordGrid(3166, 2817, 0)
        val north = CoordGrid(3168, 2816, 0)

        val crossing = shantayGateCrossing(north, gate, width = 4, length = 2)

        assertTrue(crossing.enteringDesert)
        assertEquals(CoordGrid(3168, 2818, 0), crossing.edge)
        assertEquals(CoordGrid(3168, 2819, 0), crossing.dest)
    }

    @Test
    fun `south gate crosses south to north from the desert side`() {
        val gate = CoordGrid(3166, 2817, 0)
        val south = CoordGrid(3167, 2819, 0)

        val crossing = shantayGateCrossing(south, gate, width = 4, length = 2)

        assertFalse(crossing.enteringDesert)
        assertEquals(CoordGrid(3167, 2817, 0), crossing.edge)
        assertEquals(CoordGrid(3167, 2816, 0), crossing.dest)
    }

    @Test
    fun `east gate crosses west to east from the ruins side`() {
        val gate = CoordGrid(3194, 2841, 0)
        val west = CoordGrid(3193, 2842, 0)

        val crossing = shantayGateCrossing(west, gate, width = 2, length = 4)

        assertTrue(crossing.enteringDesert)
        assertEquals(CoordGrid(3195, 2842, 0), crossing.edge)
        assertEquals(CoordGrid(3196, 2842, 0), crossing.dest)
    }

    @Test
    fun `east gate keeps the other middle lane`() {
        val gate = CoordGrid(3194, 2841, 0)
        val west = CoordGrid(3193, 2843, 0)

        val crossing = shantayGateCrossing(west, gate, width = 2, length = 4)

        assertTrue(crossing.enteringDesert)
        assertEquals(CoordGrid(3195, 2843, 0), crossing.edge)
        assertEquals(CoordGrid(3196, 2843, 0), crossing.dest)
    }

    @Test
    fun `east gate crosses east to west from the desert side`() {
        val gate = CoordGrid(3194, 2841, 0)
        val east = CoordGrid(3196, 2842, 0)

        val crossing = shantayGateCrossing(east, gate, width = 2, length = 4)

        assertFalse(crossing.enteringDesert)
        assertEquals(CoordGrid(3194, 2842, 0), crossing.edge)
        assertEquals(CoordGrid(3193, 2842, 0), crossing.dest)
    }

    @Test
    fun `standing on the gate area crosses towards the desert`() {
        val gate = CoordGrid(3166, 2817, 0)

        val crossing = shantayGateCrossing(gate, gate, width = 4, length = 2)

        assertTrue(crossing.enteringDesert)
        assertEquals(CoordGrid(3167, 2818, 0), crossing.edge)
        assertEquals(CoordGrid(3167, 2819, 0), crossing.dest)
    }
}

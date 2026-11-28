package org.rsmod.content.minigames.tempoross

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.content.minigames.tempoross.scripts.shantayGateCrossing
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid

class TemporossShantayGateTest {
    @Test
    fun `crossing from the ruins side enters the desert`() {
        val gate = CoordGrid(3166, 2817, 0)
        val west = CoordGrid(3165, 2817, 0)

        val crossing = shantayGateCrossing(west, gate, LocAngle.East)

        assertTrue(crossing.enteringDesert)
        assertEquals(CoordGrid(3167, 2817, 0), crossing.dest)
    }

    @Test
    fun `crossing from the desert side enters the ruins without a pass`() {
        val gate = CoordGrid(3166, 2817, 0)
        val east = CoordGrid(3167, 2817, 0)

        val crossing = shantayGateCrossing(east, gate, LocAngle.East)

        assertFalse(crossing.enteringDesert)
        assertEquals(CoordGrid(3165, 2817, 0), crossing.dest)
    }

    @Test
    fun `north facing gate crosses vertically`() {
        val gate = CoordGrid(3194, 2841, 0)

        val fromSouth = shantayGateCrossing(CoordGrid(3194, 2840, 0), gate, LocAngle.North)
        assertTrue(fromSouth.enteringDesert)
        assertEquals(CoordGrid(3194, 2842, 0), fromSouth.dest)

        val fromNorth = shantayGateCrossing(CoordGrid(3194, 2842, 0), gate, LocAngle.North)
        assertFalse(fromNorth.enteringDesert)
        assertEquals(CoordGrid(3194, 2840, 0), fromNorth.dest)
    }

    @Test
    fun `west and south facing gates mirror their opposite directions`() {
        val gate = CoordGrid(100, 100, 0)

        val west = shantayGateCrossing(CoordGrid(101, 100, 0), gate, LocAngle.West)
        assertTrue(west.enteringDesert)
        assertEquals(CoordGrid(99, 100, 0), west.dest)

        val south = shantayGateCrossing(CoordGrid(100, 101, 0), gate, LocAngle.South)
        assertTrue(south.enteringDesert)
        assertEquals(CoordGrid(100, 99, 0), south.dest)
    }

    @Test
    fun `standing on the gate tile crosses towards the desert`() {
        val gate = CoordGrid(3166, 2817, 0)

        val crossing = shantayGateCrossing(gate, gate, LocAngle.East)

        assertTrue(crossing.enteringDesert)
        assertEquals(CoordGrid(3167, 2817, 0), crossing.dest)
    }
}

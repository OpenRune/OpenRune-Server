package org.rsmod.content.minigames.pyramidplunder

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class SpeartrapCrossingTest {
    private val fromNorth =
        SpeartrapCrossing(CoordGrid(1926, 4472), CoordGrid(1929, 4473), CoordGrid(1927, 4477))
    private val fromWest =
        SpeartrapCrossing(CoordGrid(1930, 4451), CoordGrid(1931, 4454), CoordGrid(1927, 4453))

    @Test
    fun `crosses north to south and back in the same lane`() {
        assertEquals(CoordGrid(1928, 4471), fromNorth.across(CoordGrid(1928, 4474)))
        assertEquals(CoordGrid(1928, 4474), fromNorth.across(CoordGrid(1928, 4471)))
    }

    @Test
    fun `crosses west to east and back in the same lane`() {
        assertEquals(CoordGrid(1932, 4453), fromWest.across(CoordGrid(1929, 4453)))
        assertEquals(CoordGrid(1929, 4453), fromWest.across(CoordGrid(1932, 4453)))
    }

    @Test
    fun `clears the invisible wall before leaving the trap`() {
        assertEquals(CoordGrid(1928, 4472), fromNorth.lastLane(CoordGrid(1928, 4471)))
        assertEquals(CoordGrid(1928, 4473), fromNorth.lastLane(CoordGrid(1928, 4474)))
        assertEquals(CoordGrid(1931, 4453), fromWest.lastLane(CoordGrid(1932, 4453)))
        assertEquals(CoordGrid(1930, 4453), fromWest.lastLane(CoordGrid(1929, 4453)))
    }

    @Test
    fun `leads away from the entry when standing on the trap`() {
        assertEquals(CoordGrid(1927, 4471), fromNorth.across(CoordGrid(1927, 4473)))
        assertEquals(CoordGrid(1932, 4452), fromWest.across(CoordGrid(1930, 4452)))
    }

    @Test
    fun `keeps to the lanes between the walls`() {
        assertEquals(CoordGrid(1927, 4471), fromNorth.across(CoordGrid(1926, 4476)))
        assertEquals(CoordGrid(1932, 4453), fromWest.across(CoordGrid(1928, 4454)))
    }

    @Test
    fun `pushes a tile further away from the invisible wall`() {
        assertEquals(CoordGrid(1927, 4475), fromNorth.pushedBack(CoordGrid(1927, 4474)))
        assertEquals(CoordGrid(1927, 4474), fromNorth.pushedBack(CoordGrid(1927, 4473)))
        assertEquals(CoordGrid(1927, 4471), fromNorth.pushedBack(CoordGrid(1927, 4472)))
        assertEquals(CoordGrid(1929, 4452), fromWest.pushedBack(CoordGrid(1930, 4452)))
        assertEquals(CoordGrid(1932, 4452), fromWest.pushedBack(CoordGrid(1931, 4452)))
    }

    @Test
    fun `covers its own tiles only`() {
        assertTrue(CoordGrid(1926, 4472) in fromNorth)
        assertTrue(CoordGrid(1929, 4473) in fromNorth)
        assertFalse(CoordGrid(1927, 4474) in fromNorth)
        assertFalse(CoordGrid(1927, 4472, 1) in fromNorth)
    }
}

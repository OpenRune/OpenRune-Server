package org.rsmod.game.worldentity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

class WorldEntityTest {
    @Test
    fun `an off-centre tile on a deck turned west lands on the right root tile`() {
        val boat = boat(angle = WEST)
        assertEquals(CoordGrid(3202, 3200, 0), boat.deckToRoot(CoordGrid(1003, 1010, 0)))
    }

    @Test
    fun `the far corner tile of a deck turned north lands on the right root tile`() {
        val boat = boat(angle = NORTH)
        assertEquals(CoordGrid(3196, 3192, 0), boat.deckToRoot(CoordGrid(1007, 1015, 0)))
    }

    @Test
    fun `the near corner tile of a deck facing south lands on the right root tile`() {
        val boat = boat(angle = SOUTH)
        assertEquals(CoordGrid(3196, 3192, 0), boat.deckToRoot(CoordGrid(1000, 1000, 0)))
    }

    @Test
    fun `the deck holds its edge tiles and nothing past them`() {
        val boat = boat(angle = WEST)
        assertTrue(boat.containsDeck(CoordGrid(1000, 1000, 0)))
        assertTrue(boat.containsDeck(CoordGrid(1007, 1015, 0)))
        assertFalse(boat.containsDeck(CoordGrid(999, 1000, 0)))
        assertFalse(boat.containsDeck(CoordGrid(1008, 1000, 0)))
        assertFalse(boat.containsDeck(CoordGrid(1000, 1016, 0)))
    }

    @Test
    fun `a deck with empty zones still lists every zone to reset`() {
        val boat =
            WorldEntity(
                type = 0,
                ownerSlot = 0,
                deckSouthWest = CoordGrid(1000, 1000, 0),
                zoneWidth = 2,
                zoneLength = 4,
                deckCentreX = 8 * 128,
                deckCentreZ = 16 * 128,
                templateZones = mapOf(ZoneKey(0, 0, 0) to ZoneKey(400, 400, 0)),
                fineX = 3200 * 128,
                fineZ = 3200 * 128,
                level = 0,
                angle = SOUTH,
            )
        val zones = boat.deckZones()
        assertEquals(8, zones.size)
        assertEquals(8, zones.toSet().size)
        assertTrue(zones.all { it.level == 0 && it.x in 0 until 2 && it.z in 0 until 4 })
    }

    @Test
    fun `old deck loc changes are dropped and a client too far behind gets the whole deck`() {
        val boat = boat(angle = SOUTH)
        repeat(300) { boat.setDeckLoc(DeckLoc(id = it + 1, x = 1, z = 1, level = 0, shape = 10, angle = 0)) }
        assertEquals(300, boat.deckChangeCount)
        assertNull(boat.deckChangesFrom(0))
        assertEquals(1, boat.deckChangesFrom(299)?.size)
        assertNotNull(boat.deckChangesFrom(300 - 256))
    }

    private fun boat(angle: Int): WorldEntity =
        WorldEntity(
            type = 0,
            ownerSlot = 0,
            deckSouthWest = CoordGrid(1000, 1000, 0),
            zoneWidth = 1,
            zoneLength = 2,
            deckCentreX = 4 * 128,
            deckCentreZ = 8 * 128,
            templateZones = emptyMap(),
            fineX = 3200 * 128,
            fineZ = 3200 * 128,
            level = 0,
            angle = angle,
        )

    private companion object {
        const val SOUTH = 0
        const val WEST = 512
        const val NORTH = 1024
    }
}

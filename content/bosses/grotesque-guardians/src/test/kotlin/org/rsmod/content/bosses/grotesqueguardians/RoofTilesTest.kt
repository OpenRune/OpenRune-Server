package org.rsmod.content.bosses.grotesqueguardians

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.map.CoordGrid

class RoofTilesTest {
    private val sw = CoordGrid(1689, 4567)
    private val centre = sw.translate(8, 8)
    private val tiles = RoofTiles(sw, DefaultGameRandom())

    @Test
    fun `a blast throws straight away from Dusk until the edge or something in the way`() {
        val south = centre.translate(1, -3)
        assertEquals(south.translateZ(-5), tiles.blastLanding(centre, south) { true })

        val west = centre.translate(-2, 1)
        assertEquals(west.translateX(-6), tiles.blastLanding(centre, west) { true })

        val pillar = west.translateX(-3)
        assertEquals(west.translateX(-2), tiles.blastLanding(centre, west) { it != pillar })
        assertEquals(centre.translateZ(-6), tiles.blastLanding(centre, centre) { true })
    }

    @Test
    fun `a prison fits on the roof beside Dusk and leaves exactly one flame out`() {
        val dusk = RoofTiles.square(centre, 3).toSet()
        repeat(200) {
            val cell = tiles.prisonCentre { spot -> dusk.none { it.chebyshevDistance(spot) <= 2 } }
            val flames = tiles.prisonFlames(cell)
            assertTrue(RoofTiles.square(cell, 2).none(dusk::contains))
            assertEquals(15, flames.toSet().size)
            assertTrue(flames.all { tiles.contains(it) && it.chebyshevDistance(cell) == 2 })
        }
    }

    @Test
    fun `scattered tiles are distinct and start next to the player`() {
        val corner = sw.translate(0, 15)
        repeat(200) {
            val scattered = tiles.scattered(16, corner, reach = 2)
            assertEquals(16, scattered.toSet().size)
            assertTrue(scattered.all(tiles::contains))
            assertTrue(scattered.first().chebyshevDistance(corner) <= 2)
        }
    }
}

package org.rsmod.content.bosses.vetion

import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class VetionGeometryTest {
    private val centre = CoordGrid(3295, 10202, 1)

    @Test
    fun `a side bash covers his square and two rows beyond it`() {
        val tiles = VetionGeometry.bashTiles(centre, centre.translate(2, 0), ring = false)
        assertEquals(15, tiles.size)
        assertEquals(-1..3, tiles.minOf { it.x - centre.x }..tiles.maxOf { it.x - centre.x })
        assertEquals(-1..1, tiles.minOf { it.z - centre.z }..tiles.maxOf { it.z - centre.z })
    }

    @Test
    fun `a diagonal bash reaches the corner two tiles out`() {
        val tiles = VetionGeometry.bashTiles(centre, centre.translate(-2, 2), ring = false)
        assertEquals(19, tiles.size)
        assertTrue(centre.translate(-3, 3) in tiles)
        assertTrue(centre.translate(1, -1) in tiles)
        assertTrue(centre.translate(2, 0) !in tiles)
    }

    @Test
    fun `a ring bash or a target underneath covers one tile all round`() {
        assertEquals(25, VetionGeometry.bashTiles(centre, centre.translate(2, 0), ring = true).size)
        assertEquals(25, VetionGeometry.bashTiles(centre, centre, ring = false).size)
    }

    @Test
    fun `the reborn ring leaves only his own square safe`() {
        val bolts = VetionGeometry.ringBoltCentres(centre)
        assertEquals(8, bolts.size)
        for (dx in -4..4) {
            for (dz in -4..4) {
                val hit = VetionGeometry.boltDistance(centre.translate(dx, dz), bolts) != null
                assertEquals(maxOf(abs(dx), abs(dz)) >= 2, hit)
            }
        }
    }

    @Test
    fun `bolts strike directly, splash one tile and miss beyond`() {
        val bolt = listOf(centre)
        assertEquals(0, VetionGeometry.boltDistance(centre, bolt))
        assertEquals(1, VetionGeometry.boltDistance(centre.translate(1, -1), bolt))
        assertNull(VetionGeometry.boltDistance(centre.translate(2, 0), bolt))
    }
}

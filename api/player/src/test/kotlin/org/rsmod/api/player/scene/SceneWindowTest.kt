@file:OptIn(InternalApi::class)

package org.rsmod.api.player.scene

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.rsmod.annotations.InternalApi
import org.rsmod.game.region.Region
import org.rsmod.game.region.util.RegionRotations
import org.rsmod.game.region.zone.RegionZoneFlag
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey

class SceneWindowTest {
    @Test
    fun `map tiles resolve through the rotation of their block`() {
        val region = regionOf(STREET)

        assertEquals(tile(72, 8), STREET.toRegion(region, CoordGrid(3000, 3440)))
        assertEquals(tile(49, 50), STREET.toRegion(region, CoordGrid(3253, 3393)))
        assertEquals(tile(54, 98), STREET.toRegion(region, CoordGrid(3205, 3398)))
    }

    @Test
    fun `every tile lands in the zone the client builds it from`() {
        for (rotation in 0 until 4) {
            val block = SceneBlock(400, 424, zoneWidth = 3, zoneLength = 2, 6, 5, rotation)
            val window = SceneWindow(RegionZoneFlag.Flag1, listOf(block))
            val region = regionOf(window)
            val sent = window.buildArea(region, SceneView(7, 6), reload = true).zones

            for (x in 3200 until 3224) {
                for (z in 3392 until 3408) {
                    val source = CoordGrid(x, z)
                    val placed = window.toRegion(region, source)
                    val copy = sent.getValue(ZoneKey.from(placed))
                    val offset = RegionRotations.translateCoords(copy.rotation, ZoneGrid.from(source))

                    assertEquals(ZoneKey.from(source), copy.normalZone())
                    assertEquals(ZoneGrid(offset.x, offset.z), ZoneGrid.from(placed))
                }
            }
        }
    }

    @Test
    fun `a tile shown by two windows resolves to the window asked for`() {
        val region = regionOf(STREET, PALACE)
        val shared = CoordGrid(3211, 3399)

        assertEquals(tile(55, 92), STREET.toRegion(region, shared))
        assertEquals(tile(223, 260), PALACE.toRegion(region, shared))
    }

    @Test
    fun `zones can be shown on another level`() {
        val block = SceneBlock(400, 424, 1, 1, 6, 6, sourceLevel = 2, destLevel = 0)
        val window = SceneWindow(RegionZoneFlag.Flag1, listOf(block))

        assertEquals(tile(51, 52), window.toRegion(regionOf(window), CoordGrid(3203, 3396, 2)))
    }

    @Test
    fun `build area is centred on the view and holds only its own window`() {
        val region = regionOf(STREET, PALACE)
        val area = PALACE.buildArea(region, SceneView(27, 32), reload = false)

        assertEquals(tile(21 * 8, 26 * 8), area.base)
        assertEquals(ZoneKey.from(tile(27 * 8, 32 * 8)), area.center)
        assertEquals(PALACE.zones.values.toSet(), area.zones.values.toSet())
    }

    @Test
    fun `overlapping blocks are refused`() {
        val block = SceneBlock(400, 424, 2, 2, 6, 6)
        assertThrows(IllegalArgumentException::class.java) {
            SceneWindow(RegionZoneFlag.Flag1, listOf(block, block.copy(destX = 7)))
        }
    }

    private fun regionOf(vararg windows: SceneWindow): Region {
        val region = Region(SOUTH_WEST, SOUTH_WEST.translate(448, 448), uid = 0, slot = 0)
        for (window in windows) {
            for ((zone, copy) in window.zones) {
                val southWestZone = region.southWestZone
                region.registerZone(copy, zone.translate(southWestZone.x, southWestZone.z))
            }
        }
        return region
    }

    private fun tile(x: Int, z: Int): CoordGrid = SOUTH_WEST.translate(x, z)

    private companion object {
        val SOUTH_WEST = CoordGrid(6400, 128)

        val STREET =
            SceneWindow(
                RegionZoneFlag.Flag1,
                listOf(
                    SceneBlock(372, 429, 7, 5, 6, 0),
                    SceneBlock(400, 424, 8, 7, 6, 5, rotation = 1),
                ),
            )

        val PALACE =
            SceneWindow(
                RegionZoneFlag.Flag3,
                listOf(SceneBlock(400, 424, 8, 12, 27, 26, rotation = 1)),
            )
    }
}

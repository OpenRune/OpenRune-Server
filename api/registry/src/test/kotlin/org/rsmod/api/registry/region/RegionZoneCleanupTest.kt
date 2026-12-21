package org.rsmod.api.registry.region

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.rsmod.game.region.Region
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

class RegionZoneCleanupTest {
    @Test
    fun `clear drops zone mappings`() {
        val region = newRegion()
        val normalZone = ZoneKey.from(NORMAL_COORDS)
        val regionZone = ZoneKey.from(SOUTH_WEST)
        region.registerZone(RegionZoneCopy(normalZone, rotation = 0, flag = null), regionZone)

        val normalDelta = NORMAL_COORDS - normalZone.toCoords()
        assertEquals(regionZone.toCoords() + normalDelta, region.normal[NORMAL_COORDS])

        region.clear()

        assertThrows<IllegalStateException> { region.normal[NORMAL_COORDS] }
    }

    @Test
    fun `clear drops remapped loc coords`() {
        val region = newRegion()
        region.remapLocCoords(SOUTH_WEST, NORMAL_COORDS)
        assertEquals(NORMAL_COORDS, region.remappedLocCoords(SOUTH_WEST))

        region.clear()

        assertNull(region.remappedLocCoords(SOUTH_WEST))
    }

    private fun newRegion(): Region =
        Region(
            southWest = SOUTH_WEST,
            northEast = SOUTH_WEST.translate(SQUARE_LENGTH, SQUARE_LENGTH),
            uid = 1,
            slot = 0,
        )

    private companion object {
        const val SQUARE_LENGTH = 128

        val SOUTH_WEST = CoordGrid(10304, 64)
        val NORMAL_COORDS = CoordGrid(3222, 3218)
    }
}

package org.rsmod.content.minigames.gotr.quest

import org.rsmod.api.repo.region.RegionStaticTemplate
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.region.zone.RegionZoneFlag
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/**
 * The private copies the quest plays in, laid out like the live ones. Every tile in this package is
 * a tile of the map a copy is made of.
 */
internal object EyeMap {
    val BASEMENT: RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(386, 1193) {
                regionZoneX = 5
                regionZoneZ = 5
                zoneWidth = 6
                zoneLength = 6
            }
        }

    val QUIET_TEMPLE: RegionTemplate = temple(zoneX = 296, zoneZ = 700)

    val BESIEGED_TEMPLE: RegionTemplate = temple(zoneX = 304, zoneZ = 708)

    /** The temple of old, with the one of today a level above it for the end of the vision. */
    val PAST_TEMPLE: RegionTemplate =
        RegionTemplate.create {
            for (x in 1..14) {
                this[x, 2, 0] = ZoneKey(296, 713, 0).uniqueFlag(RegionZoneFlag.Flag1)
                if (x in 4..11) continue
                for (z in 3..10) {
                    this[x, z, 0] = ZoneKey(296, 712, 0).uniqueFlag(RegionZoneFlag.Flag1)
                }
            }
            copy(296, 712, 0) {
                regionZoneX = 4
                regionZoneZ = 3
                zoneWidth = 8
                zoneLength = 8
            }
            for (z in 3..11) {
                for (x in 2..3) this[x, z, 1] = ZoneKey(444 + x, 1180 + z, 0)
                for (x in 4..11) this[x, z, 1] = ZoneKey(292 + x, 700 + z, 0)
                for (x in 12..14) this[x, z, 1] = ZoneKey(444 + x, 1180 + z, 0)
            }
        }

    val MIND_ALTAR: RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(344, 600) {
                regionZoneX = 2
                regionZoneZ = 4
                zoneWidth = 12
                zoneLength = 8
            }
        }

    val WATER_ALTAR: RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(336, 600) {
                regionZoneX = 1
                regionZoneZ = 2
                zoneWidth = 8
                zoneLength = 12
            }
            copyAllLevels(344, 600) {
                regionZoneX = 9
                regionZoneZ = 2
                zoneWidth = 6
                zoneLength = 8
            }
        }

    /** Where the portal of the Wizards' Tower lets out, in front of the portal back. */
    val QUIET_TEMPLE_ENTRANCE = CoordGrid(2399, 5630)
    val BESIEGED_TEMPLE_ENTRANCE = CoordGrid(2463, 5694)
    val TOWER_BASEMENT = CoordGrid(3104, 9573)

    /** The rock around the temple fills the sides of the copy. */
    private fun temple(zoneX: Int, zoneZ: Int): RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(zoneX, zoneZ) {
                regionZoneX = 4
                regionZoneZ = 2
                zoneWidth = 8
                zoneLength = 12
            }
            rock(445, atRegionZoneX = 1)
            rock(456, atRegionZoneX = 12)
        }

    private fun RegionStaticTemplate.rock(zoneX: Int, atRegionZoneX: Int) =
        copyAllLevels(zoneX, 1180) {
            regionZoneX = atRegionZoneX
            regionZoneZ = 2
            zoneWidth = 3
            zoneLength = 12
        }
}

package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.table.MusicRow
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/** The map copies and scenery that the ruin scenes and the guardian fight share. */
object BimRuins {
    val ENTRANCE: RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(372, 435) {
                regionZoneX = 6
                regionZoneZ = 6
                zoneWidth = 4
                zoneLength = 4
            }
        }

    val INTERIOR: RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(366, 719) {
                regionZoneX = 5
                regionZoneZ = 4
                zoneWidth = 6
                zoneLength = 6
            }
        }

    const val MUSIC = "dbrow.music_camdozaal_ruins"
    const val PILLAR = "loc.bim_boss_rock"
    const val PILLAR_SCENERY = "loc.bim_boss_rock_cutscene"
    const val PILLAR_BROKEN = "loc.bim_boss_rock_mined"

    val OUTSIDE = CoordGrid(2998, 3494)
    val INSIDE = CoordGrid(2952, 5762)
    val EXIT = CoordGrid(2951, 5761)
    val BAG = CoordGrid(2950, 5769)
    val CHAMBER = CoordGrid(2953, 5769)
    val GUARDIAN_POST = CoordGrid(2952, 5778)
    val DOOR_LEFT = CoordGrid(2951, 5780)
    val DOOR_RIGHT = CoordGrid(2954, 5780)

    val PILLARS: Map<CoordGrid, LocAngle> =
        mapOf(
            CoordGrid(2958, 5771) to LocAngle.North,
            CoordGrid(2958, 5778) to LocAngle.North,
            CoordGrid(2947, 5778) to LocAngle.South,
            CoordGrid(2947, 5771) to LocAngle.South,
        )
}

/** The copied cavern starts out looted and opened up, as it stays after the quest. */
internal fun BimSet.sealChamber() {
    raisePillars(BimRuins.PILLAR_SCENERY)
    clear(BimRuins.DOOR_RIGHT)
    place("loc.bim_ruins_door_closed", BimRuins.DOOR_LEFT)
    place(
        "loc.bim_willows_bag_cutscene",
        BimRuins.BAG,
        angle = LocAngle.South,
        shape = LocShape.CentrepieceDiagonal,
    )
}

internal fun BimSet.raisePillars(loc: String) {
    for ((tile, angle) in BimRuins.PILLARS) {
        place(loc, tile, angle)
    }
}

internal fun ProtectedAccess.playRuinsMusic() {
    musicPlay(MusicRow.getRow(BimRuins.MUSIC))
}

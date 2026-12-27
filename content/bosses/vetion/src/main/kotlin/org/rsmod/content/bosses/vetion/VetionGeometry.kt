package org.rsmod.content.bosses.vetion

import kotlin.math.sign
import org.rsmod.map.CoordGrid

internal object VetionGeometry {
    private const val SIZE = 3
    private const val BASH_REACH = 2
    private const val RING_BOLT_OFFSET = 3

    fun centre(southWest: CoordGrid): CoordGrid = southWest.translate(SIZE / 2, SIZE / 2)

    /**
     * The tiles a shield bash covers. Without a direction it is the boss's own square plus a ring
     * one tile thick; otherwise his square swept two tiles towards the target, which makes a band
     * two tiles thick on that side or diagonal.
     */
    fun bashTiles(centre: CoordGrid, target: CoordGrid, ring: Boolean): Set<CoordGrid> {
        val dx = bashStep(target.x - centre.x)
        val dz = bashStep(target.z - centre.z)
        if (ring || (dx == 0 && dz == 0)) return square(centre, BASH_REACH)
        val tiles = mutableSetOf<CoordGrid>()
        for (step in 0..BASH_REACH) {
            tiles += square(centre.translate(dx * step, dz * step), 1)
        }
        return tiles
    }

    fun ringBoltCentres(centre: CoordGrid): List<CoordGrid> =
        (-1..1).flatMap { dx -> (-1..1).map { dz -> dx to dz } }
            .filter { (dx, dz) -> dx != 0 || dz != 0 }
            .map { (dx, dz) -> centre.translate(dx * RING_BOLT_OFFSET, dz * RING_BOLT_OFFSET) }

    /** How close [tile] is to the nearest bolt: 0 is a direct hit, 1 the splash, null untouched. */
    fun boltDistance(tile: CoordGrid, bolts: Collection<CoordGrid>): Int? =
        bolts
            .filter { it.level == tile.level }
            .minOfOrNull { it.chebyshevDistance(tile) }
            ?.takeIf { it <= 1 }

    private fun bashStep(offset: Int): Int = if (offset in -1..1) 0 else offset.sign

    private fun square(centre: CoordGrid, radius: Int): Set<CoordGrid> {
        val tiles = mutableSetOf<CoordGrid>()
        for (dx in -radius..radius) {
            for (dz in -radius..radius) tiles += centre.translate(dx, dz)
        }
        return tiles
    }
}

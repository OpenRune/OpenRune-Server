package org.rsmod.content.bosses.grotesqueguardians

import kotlin.math.abs
import kotlin.math.sign
import org.rsmod.api.random.GameRandom
import org.rsmod.map.CoordGrid

/** Picks tiles on the 16x16 arena, whose south-western tile is [sw]. */
internal class RoofTiles(private val sw: CoordGrid, private val random: GameRandom) {
    fun contains(tile: CoordGrid): Boolean =
        tile.level == sw.level && tile.x - sw.x in 0 until SIZE && tile.z - sw.z in 0 until SIZE

    /** [count] different tiles, the first of them within [reach] of [player]. */
    fun scattered(count: Int, player: CoordGrid, reach: Int): List<CoordGrid> {
        val tiles = LinkedHashSet<CoordGrid>()
        tiles += around(player, reach).let { it[random.of(it.size)] }
        while (tiles.size < count) tiles += any()
        return tiles.toList()
    }

    fun any(): CoordGrid = sw.translate(random.of(SIZE), random.of(SIZE))

    /** The middle of a prison that fits on the roof, out of every spot that is [clear]. */
    fun prisonCentre(clear: (CoordGrid) -> Boolean): CoordGrid {
        val span = PRISON_RADIUS..(SIZE - 2 - PRISON_RADIUS)
        val spots = span.flatMap { x -> span.map { z -> sw.translate(x, z) } }.filter(clear)
        return spots[random.of(spots.size)]
    }

    /** The flames around [centre], leaving out the one the player can escape through. */
    fun prisonFlames(centre: CoordGrid): List<CoordGrid> {
        val ring =
            square(centre, PRISON_RADIUS).filter {
                it.chebyshevDistance(centre) == PRISON_RADIUS
            }
        return ring - ring[random.of(ring.size)]
    }

    /**
     * Where a blast from the middle of a guardian throws a player: straight away from it along the
     * axis they're furthest out on, as far as [clear] tiles go.
     */
    fun blastLanding(
        centre: CoordGrid,
        player: CoordGrid,
        clear: (CoordGrid) -> Boolean,
    ): CoordGrid {
        val dx = player.x - centre.x
        val dz = player.z - centre.z
        val (stepX, stepZ) =
            when {
                abs(dx) > abs(dz) -> dx.sign to 0
                dz != 0 -> 0 to dz.sign
                else -> 0 to -1
            }
        var landing = player
        repeat(BLAST_TILES) {
            val next = landing.translate(stepX, stepZ)
            if (!contains(next) || !clear(next)) return landing
            landing = next
        }
        return landing
    }

    private fun around(tile: CoordGrid, reach: Int): List<CoordGrid> =
        square(tile, reach).filter(::contains).ifEmpty { listOf(any()) }

    internal companion object {
        const val SIZE = 16
        const val PRISON_RADIUS = 2
        const val BLAST_TILES = 6

        fun square(centre: CoordGrid, radius: Int): List<CoordGrid> =
            (-radius..radius).flatMap { dx ->
                (-radius..radius).map { dz -> centre.translate(dx, dz) }
            }
    }
}

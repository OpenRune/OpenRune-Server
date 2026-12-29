package org.rsmod.content.bosses.vorkath

import kotlin.math.abs
import kotlin.math.sign
import org.rsmod.api.random.GameRandom
import org.rsmod.map.CoordGrid

/** Picks crater tiles, measured from the south-west corner of Vorkath's body ([sw] below). */
internal class VorkathTiles(private val blocked: (CoordGrid) -> Boolean) {
    /** Where projectiles leave from: halfway to the player, no further than his head reaches. */
    fun head(sw: CoordGrid, target: CoordGrid): CoordGrid {
        val centre = sw.translate(CENTRE, CENTRE)
        return centre.translate(
            ((target.x - centre.x) / 2).coerceIn(-HEAD_REACH, HEAD_REACH),
            ((target.z - centre.z) / 2).coerceIn(-HEAD_REACH, HEAD_REACH),
        )
    }

    /**
     * One pool in each 3x3 cell of the crater around the body, two more along each wall, and one
     * under the player. Cells with no free tile are skipped.
     */
    fun acidPools(sw: CoordGrid, target: CoordGrid, random: GameRandom): List<CoordGrid> {
        val pools = linkedSetOf(target)
        for (cellX in 0 until CELLS) {
            for (cellZ in 0 until CELLS) {
                val corner = sw.translate(CELL_ORIGIN + cellX * CELL, CELL_ORIGIN + cellZ * CELL)
                val free = cellTiles(corner).filter { isFree(sw, it) }
                if (free.isNotEmpty()) pools += free[random.of(free.size)]
            }
        }
        for (along in WALL_SPANS) {
            pools += sw.translate(random.of(along), ARENA_MIN)
            pools += sw.translate(random.of(along), ARENA_MAX)
            pools += sw.translate(ARENA_MIN, random.of(along))
            pools += sw.translate(ARENA_MAX, random.of(along))
        }
        return pools.filter { isFree(sw, it) }
    }

    /**
     * Where the zombified spawn lands: eight tiles from the player if it can walk straight at them
     * from there, otherwise the closest distance to that which works. Null when boxed in.
     */
    fun spawnLanding(sw: CoordGrid, target: CoordGrid, random: GameRandom): CoordGrid? {
        for (distance in LANDING_DISTANCES) {
            val ring = ring(target, distance).filter { inArena(sw, it) && hasClearWalk(sw, it, target) }
            if (ring.isNotEmpty()) return ring[random.of(ring.size)]
        }
        return null
    }

    /** The free tile around the body closest to the player, so loot is never under the dragon. */
    fun loot(sw: CoordGrid, player: CoordGrid): CoordGrid =
        LOOT_OFFSETS.map { (dx, dz) -> sw.translate(dx, dz) }
            .filterNot(blocked)
            .minWithOrNull(compareBy({ it.chebyshevDistance(player) }, { steps(it, player) })) ?: sw

    private fun steps(a: CoordGrid, b: CoordGrid): Int = abs(a.x - b.x) + abs(a.z - b.z)

    private fun cellTiles(corner: CoordGrid): List<CoordGrid> =
        (0 until CELL).flatMap { dx -> (0 until CELL).map { dz -> corner.translate(dx, dz) } }

    private fun ring(centre: CoordGrid, distance: Int): List<CoordGrid> =
        (-distance..distance).flatMap { step ->
            listOf(
                centre.translate(step, -distance),
                centre.translate(step, distance),
                centre.translate(-distance, step),
                centre.translate(distance, step),
            )
        }.distinct()

    /** Follows the route an npc takes: diagonally while it can, then straight. */
    private fun hasClearWalk(sw: CoordGrid, from: CoordGrid, to: CoordGrid): Boolean {
        var at = from
        while (at.chebyshevDistance(to) > 1) {
            if (!isFree(sw, at)) return false
            at = at.translate((to.x - at.x).sign, (to.z - at.z).sign)
        }
        return isFree(sw, at)
    }

    private fun isFree(sw: CoordGrid, tile: CoordGrid): Boolean = !isBody(sw, tile) && !blocked(tile)

    private fun isBody(sw: CoordGrid, tile: CoordGrid): Boolean =
        tile.x - sw.x in 0 until BODY && tile.z - sw.z in 0 until BODY

    private fun inArena(sw: CoordGrid, tile: CoordGrid): Boolean =
        tile.x - sw.x in ARENA_MIN..ARENA_MAX && tile.z - sw.z in ARENA_MIN..ARENA_MAX

    internal companion object {
        const val BODY = 7
        const val ARENA_MIN = -8
        const val ARENA_MAX = 14

        private const val CENTRE = BODY / 2
        private const val HEAD_REACH = 2
        private const val CELL = 3
        private const val CELLS = 7
        private const val CELL_ORIGIN = -7
        private val WALL_SPANS = listOf(-3..-1, 7..9)
        private val LANDING_DISTANCES = listOf(8, 7, 9, 6, 10, 5, 4, 3, 2)
        private val LOOT_OFFSETS =
            listOf(-1 to -1, 3 to -1, 7 to -1, -1 to 3, 7 to 3, -1 to 7, 3 to 7, 7 to 7)
    }
}

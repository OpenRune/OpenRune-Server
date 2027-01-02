package org.rsmod.content.bosses.moons.blood

import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.IdentityHashMap
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.content.bosses.moons.Moon
import org.rsmod.content.bosses.moons.MoonsFights
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Singleton
class BloodPools @Inject constructor(private val deps: BossDeps, private val fights: MoonsFights) {
    private val filled = mutableSetOf<CoordGrid>()

    /**
     * Drops one pool into every 3x3 block of the arena. A pool that lands on another one is lost,
     * unless this is a [refill], which only picks free tiles.
     */
    fun rain(refill: Boolean) {
        val pools =
            RAIN_BLOCKS.mapNotNull { block ->
                val free = block.filter { it !in filled }
                val picked = if (refill) free else block
                picked.getOrNull(deps.random.of(0, picked.lastIndex))?.takeIf { it in free }
            }
        fill(pools, RAIN_DRAIN_SEQ, RAIN_DRAIN)
        val struck = nobody()
        deps.worldQueues.add(RAIN_DRAIN) { fights.poolHit(pools.toSet(), RAIN_DAMAGE, hitDelay = 1, struck) }
    }

    /** Rings the Moon with pools. Only the [first] ring gives players a moment to get off it. */
    fun ring(first: Boolean) {
        fill(RING, RING_DRAIN_SEQ, RING_DRAIN)
        val struck = nobody()
        for (age in if (first) listOf(RING_DRAIN) else listOf(1, RING_DRAIN)) {
            deps.worldQueues.add(age) { fights.poolHit(RING, RING_DAMAGE, hitDelay = 2, struck) }
        }
    }

    private fun fill(pools: Collection<CoordGrid>, drainSeq: String, drainAt: Int) {
        val locs =
            pools.map { tile ->
                filled += tile
                deps.locRepo
                    .add(tile, POOL_LOC, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
                    .also { deps.worldRepo.locAnim(it, POOL_SEQ) }
            }
        deps.worldQueues.add(drainAt) { locs.forEach { deps.worldRepo.locAnim(it, drainSeq) } }
        deps.worldQueues.add(LIFETIME) {
            locs.forEach { deps.locRepo.del(it, Int.MAX_VALUE) }
            filled -= pools.toSet()
        }
    }

    private fun nobody(): MutableSet<Player> = Collections.newSetFromMap(IdentityHashMap())

    private companion object {
        const val POOL_LOC = "loc.pmoon_boss_blood_pool"
        const val POOL_SEQ = "seq.vfx_djinn_blood_pool_idle_01"
        const val RAIN_DRAIN_SEQ = "seq.vfx_djinn_blood_pool_despawn_01"
        const val RING_DRAIN_SEQ = "seq.vfx_djinn_blood_pool_despawn_02"
        const val LIFETIME = 5
        const val RAIN_DRAIN = 4
        const val RING_DRAIN = 3
        const val BLOCK_SIZE = 3
        val RAIN_DAMAGE = 0..9
        val RING_DAMAGE = 3..6

        val RING = BloodArena.perimeter(-1, Moon.BOSS_SIZE).map { (dx, dz) -> tile(dx, dz) }.toSet()

        val RAIN_BLOCKS =
            Moon.RAIN_SPAN.step(BLOCK_SIZE).flatMap { west ->
                Moon.RAIN_SPAN.step(BLOCK_SIZE).map { south ->
                    List(BLOCK_SIZE * BLOCK_SIZE) { tile(west + it / BLOCK_SIZE, south + it % BLOCK_SIZE) }
                }
            }

        fun tile(dx: Int, dz: Int): CoordGrid = Moon.Blood.southWest.translate(dx, dz)
    }
}

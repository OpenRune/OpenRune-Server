package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

internal const val SWEEPER_QUEUE = "queue.roguesden_sweeper"
internal const val TRAP_QUEUE = "queue.roguesden_trap"
internal const val SPIN_BLADES_QUEUE = "queue.roguesden_spin_blades"

/** Knows which traps and sweeping obstacles a player on a tile has to deal with. */
@Singleton
class MazeHazards
@Inject
constructor(
    private val locRepo: LocRepository,
    private val guards: RogueGuards,
    private val mapClock: MapClock,
) {
    private val sweepers = MazeSweeper.entries.associateBy { it.loc.asRSCM(RSCMType.LOC) }
    private val traps = MazeTrap.entries.associateBy { it.loc.asRSCM(RSCMType.LOC) }
    private val disarmedUntil = HashMap<CoordGrid, Int>()

    /**
     * Has to run after players moved. Traps only go off once a player stopped on them, which makes
     * it safe to run across them, and catch the player before their next step.
     */
    fun check(player: Player) {
        val queues = player.queueList
        if (player.isDelayed || QUEUES.any { it in queues }) return
        if (guards.watching(player) != null) {
            player.strongQueue(GUARD_QUEUE, 1)
            return
        }
        if (SpinBlades.entries.any { it.sweeps(player.coords, mapClock.cycle) }) {
            player.strongQueue(SPIN_BLADES_QUEUE, 1)
            return
        }
        if (sweeperAt(player.coords) != null) {
            player.strongQueue(SWEEPER_QUEUE, 1)
            return
        }
        val trap = trapAt(player.coords) ?: return
        if (trap.type.alwaysMoving || !player.hasMovedThisCycle) {
            player.strongQueue(TRAP_QUEUE, 1)
        }
    }

    internal fun sweeperAt(tile: CoordGrid): Hazard<MazeSweeper>? =
        locsAround(tile, sweepers).firstOrNull { it.type.dive(it.loc, tile) != null }

    /** The trap that goes off under a player on [tile], unless someone disarmed it. */
    internal fun trapAt(tile: CoordGrid): Hazard<MazeTrap>? {
        if (mapClock < (disarmedUntil[tile] ?: 0)) return null
        return locsAround(tile, traps).firstOrNull { it.type.catches(it.loc, tile) }
    }

    internal fun disarm(triggerTile: CoordGrid, ticks: Int = DISARM_TICKS) {
        disarmedUntil[triggerTile] = mapClock + ticks
    }

    /** Obstacles cover up to three tiles, starting from their south-western one. */
    private fun <T> locsAround(tile: CoordGrid, types: Map<Int, T>): Sequence<Hazard<T>> =
        sequenceOf(-2 to -2, -2 to 1, 1 to -2, 1 to 1)
            .map { (dx, dz) -> ZoneKey.from(tile.translate(dx, dz)) }
            .distinct()
            .flatMap(locRepo::findAll)
            .mapNotNull { loc ->
                val type = types[loc.id] ?: return@mapNotNull null
                val config = ServerCacheManager.getObject(loc.id) ?: return@mapNotNull null
                Hazard(type, BoundLocInfo(loc, config))
            }

    internal data class Hazard<T>(val type: T, val loc: BoundLocInfo)

    private companion object {
        val QUEUES = listOf(SWEEPER_QUEUE, TRAP_QUEUE, GUARD_QUEUE, SPIN_BLADES_QUEUE)

        /** UNVERIFIED: long enough to stand on the trap for a moment, as players do. */
        const val DISARM_TICKS = 10
    }
}

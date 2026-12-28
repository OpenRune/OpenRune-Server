package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.zone.ZoneKey

/** The guards roam their part of the maze and throw out everyone they catch sight of up close. */
@Singleton
class RogueGuards
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val rayCast: RayCastValidator,
    private val mapClock: MapClock,
) {
    /** The guard that has noticed [player], if there is one. */
    internal fun watching(player: Player): Npc? =
        npcRepo.findAll(ZoneKey.from(player.coords), zoneRadius = 1).firstOrNull { guard ->
            TYPES.any(guard::isType) &&
                guard.vars[BLINDED_UNTIL] <= mapClock.cycle &&
                guard.coords.chebyshevDistance(player.coords) <= NOTICE_RANGE &&
                rayCast.hasLineOfSight(guard.coords, player.coords)
        }

    /** Guards keep walking while they can't see. */
    internal fun blind(guard: Npc) {
        guard.vars[BLINDED_UNTIL] = mapClock.cycle + BLIND_TICKS
    }

    internal companion object {
        val TYPES =
            listOf("npc.roguesden_guard1", "npc.roguesden_guard2", "npc.roguesden_guard3")

        private const val BLINDED_UNTIL = "varn.roguesden_guard_blinded"

        /** UNVERIFIED: no guard minded players who were three tiles away, and none got closer. */
        private const val NOTICE_RANGE = 2

        /** UNVERIFIED: players are past the guard within five ticks after throwing the powder. */
        private const val BLIND_TICKS = 10
    }
}

package org.rsmod.content.minigames.roguesden

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer1
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.zone.ZoneKey

/** The guards roam their part of the maze and go after everyone they catch sight of up close. */
@Singleton
class RogueGuards
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val rayCast: RayCastValidator,
    private val interactions: AiPlayerInteractions,
) {
    /** Guards look before players move, and only go after [player] on their next turn. */
    internal fun lookOutFor(player: Player) {
        val seenAt = player.previousCoords
        npcRepo
            .findAll(ZoneKey.from(seenAt), zoneRadius = 1)
            .filter { guard ->
                TYPES.any(guard::isType) &&
                    guard.mode == guard.defaultMode &&
                    guard.coords.chebyshevDistance(seenAt) <= NOTICE_RANGE &&
                    rayCast.hasLineOfSight(guard.coords, seenAt)
            }
            .forEach { it.opPlayer1(player, interactions) }
    }

    /** Stops [guard] until the powder hits. Dazed guards only finish the steps they had left. */
    internal fun blind(guard: Npc, flightTicks: Int) {
        guard.resetMode()
        guard.mode = NpcMode.None
        guard.delay(flightTicks)
    }

    internal companion object {
        val TYPES =
            listOf("npc.roguesden_guard1", "npc.roguesden_guard2", "npc.roguesden_guard3")

        private const val NOTICE_RANGE = 3
    }
}

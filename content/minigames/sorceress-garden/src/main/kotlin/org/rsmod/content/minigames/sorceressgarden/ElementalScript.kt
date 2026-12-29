package org.rsmod.content.minigames.sorceressgarden

import jakarta.inject.Inject
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer1
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.script.onAiApPlayer1
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ElementalScript
@Inject
constructor(
    private val players: PlayerRepository,
    private val interactions: AiPlayerInteractions,
    private val rayCast: RayCastValidator,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (garden in SorceressGardenRow.all()) {
            for (elemental in garden.elementals) {
                onAiTimer(elemental) { npc.keepWatch() }
                onAiApPlayer1(elemental) { banish(it.target, garden.landing) }
            }
        }
        onPlayerQueueWithArgs<CoordGrid>(CAUGHT_QUEUE) {
            stopAction()
            telejump(it.args, TeleportType.Exempt)
        }
    }

    private fun Npc.keepWatch() {
        if (isDelayed) return
        val intruder = findIntruders().firstOrNull() ?: return
        interactsWhenUnderTarget = true
        apPlayer1(intruder, interactions)
    }

    /**
     * The spell takes a moment, and does nothing to a [target] who got behind a hedge by then. The
     * elemental stays after them until it sees them again, or until they leave or log out.
     */
    private suspend fun StandardNpcAccess.banish(target: Player, landing: CoordGrid) {
        anim("seq.100_osman_seasons_elemental_point")
        delay(CAST_TICKS)
        if (!target.isValidTarget()) return
        target.mes(SPOTTED)
        if (target.isDelayed || !npc.canSee(target)) return
        val others = npc.findIntruders() - target
        for (other in others) other.mes(SPOTTED)
        for (intruder in others + target) intruder.strongQueue(CAUGHT_QUEUE, 1, landing)
        resetMode()
    }

    /** Players who are busy with a gate, a tree or some herbs are out of their reach. */
    private fun Npc.findIntruders(): List<Player> =
        players
            .findAll(ZoneKey.from(coords), zoneRadius = 1)
            .filter { !it.isDelayed && isAhead(it.coords) && canSee(it) }
            .toList()

    /** Standing right beside or behind an elemental is safe, as the wiki's guides make use of. */
    private fun Npc.isAhead(tile: CoordGrid): Boolean {
        if (tile == coords) return true
        if (coords.chebyshevDistance(lastProcessedCoord) != 1) return false
        val xStep = coords.x - lastProcessedCoord.x
        val zStep = coords.z - lastProcessedCoord.z
        return (1..SIGHT_RANGE).any { tile == coords.translate(xStep * it, zStep * it) }
    }

    private fun Npc.canSee(player: Player): Boolean =
        isWithinDistance(player, attackRange) && rayCast.hasLineOfSight(player.coords, coords)

    private companion object {
        const val CAUGHT_QUEUE = "queue.sorceress_garden_caught"

        /** From the RuneLite plugins that the patrols are from. */
        const val SIGHT_RANGE = 3
        const val CAST_TICKS = 2
        const val SPOTTED =
            "You've been spotted by an elemental and teleported out of its garden."
    }
}

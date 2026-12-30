package org.rsmod.content.minigames.sorceressgarden

import jakarta.inject.Inject
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer1
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.script.onAiApPlayer1
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionPlayer
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

// UNVERIFIED: the effects and their timing, and the chase, were only seen on a Leagues world.
class ElementalScript
@Inject
constructor(
    private val players: PlayerRepository,
    private val interactions: AiPlayerInteractions,
    private val rayCast: RayCastValidator,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (garden in SorceressGardenRow.all()) {
            for (elemental in garden.elementals) {
                onAiTimer(elemental) { npc.keepWatch(garden) }
                onAiApPlayer1(elemental) { banish(it.target, garden) }
            }
        }
        onPlayerQueueWithArgs<CoordGrid>(CAUGHT_QUEUE) { getThrownOut(it.args) }
    }

    /**
     * Intruders are caught right away, except for those on the tile of the elemental. It steps away
     * from them first, and then stays after them until it sees them or they leave its garden.
     */
    private fun Npc.keepWatch(garden: SorceressGardenRow) {
        val chase = interaction as? InteractionPlayer
        if (chase != null) {
            if (chase.target.coords !in garden) resetMode()
            return
        }
        val intruder = findIntruder(garden) ?: return
        apPlayer1(intruder, interactions)
    }

    private fun StandardNpcAccess.banish(target: Player, garden: SorceressGardenRow) {
        if (!target.canBeCaught(garden)) return
        resetMode()
        anim("seq.100_osman_seasons_elemental_point")
        npc.faceSquare(target.coords)
        worldRepo.curse(npc, target, "projanim.sorceress_garden_elemental_curse")
        target.soundSynth("synth.stun_all")
        target.strongQueue(CAUGHT_QUEUE, 1, garden.landing)
    }

    private suspend fun ProtectedAccess.getThrownOut(landing: CoordGrid) {
        stopAction()
        delay(2)
        mes("You've been spotted by an elemental and teleported out of its garden.")
        fadeOut()
        delay(2)
        telejump(landing, TeleportType.Exempt)
        delay(1)
        fadeIn()
        soundSynth("synth.stunned")
    }

    private fun Npc.findIntruder(garden: SorceressGardenRow): Player? =
        players.findAll(ZoneKey.from(coords), zoneRadius = 1).firstOrNull {
            it.canBeCaught(garden) && isAhead(it.coords) && rayCast.hasLineOfSight(it.coords, coords)
        }

    /** Players who are busy with a gate, a tree or some herbs are out of reach. */
    private fun Player.canBeCaught(garden: SorceressGardenRow): Boolean =
        coords in garden && !isDelayed && CAUGHT_QUEUE !in queueList

    private operator fun SorceressGardenRow.contains(tile: CoordGrid): Boolean =
        tile.level == southWest.level &&
            tile.x in southWest.x..northEast.x &&
            tile.z in southWest.z..northEast.z

    /** Standing right beside or behind an elemental is safe. */
    private fun Npc.isAhead(tile: CoordGrid): Boolean {
        if (tile == coords) return true
        if (coords.chebyshevDistance(lastProcessedCoord) != 1) return false
        val xStep = coords.x - lastProcessedCoord.x
        val zStep = coords.z - lastProcessedCoord.z
        return (1..SIGHT_RANGE).any { tile == coords.translate(xStep * it, zStep * it) }
    }

    private companion object {
        const val CAUGHT_QUEUE = "queue.sorceress_garden_caught"
        const val SIGHT_RANGE = 3
    }
}

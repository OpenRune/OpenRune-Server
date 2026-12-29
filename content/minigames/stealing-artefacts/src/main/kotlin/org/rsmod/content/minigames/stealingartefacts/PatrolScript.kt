package org.rsmod.content.minigames.stealingartefacts

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import kotlin.math.abs
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PatrolScript
@Inject
constructor(
    private val players: PlayerRepository,
    private val playerList: PlayerList,
    private val rayCast: RayCastValidator,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (type in PATROLS + BRIDGE_GUARD) onAiTimer(type) { npc.keepWatch() }
        onEvent<NpcStateEvents.Create> { npc.watchBridge() }
        onPlayerQueue(CAUGHT_QUEUE) { getCaught() }
    }

    /**
     * Guards turn to whoever they notice and catch them on their next turn, unless they got out of
     * sight by then. Bridge guards keep an eye on players even after that, until the engine makes
     * them lose interest, which is what lets players lure them into looking away from the bridge.
     */
    private fun Npc.keepWatch() {
        val watched = facingTarget(playerList)
        if (watched != null && watched.isSuspicious && canSee(watched)) {
            watched.strongQueue(CAUGHT_QUEUE, 1)
            return resetMode()
        }
        val suspect =
            players.findAll(ZoneKey.from(coords), zoneRadius = 1).firstOrNull {
                it.isSuspicious && canSee(it) && isLookingAt(it)
            }
        when {
            suspect != null -> playerFace(suspect)
            watched != null && defaultMode == NpcMode.Patrol -> resetMode()
        }
    }

    // UNVERIFIED: range and field of view are worked out from the spots the wiki's guides wait on.
    // Several of those are doorways that are only safe if the line is drawn from the player.
    private fun Npc.canSee(player: Player): Boolean =
        isWithinDistance(player, SIGHT_RANGE) && rayCast.hasLineOfSight(player.coords, coords)

    private fun Npc.isLookingAt(player: Player): Boolean {
        val xOff = player.coords.x - coords.x
        val zOff = player.coords.z - coords.z
        val distance = coords.chebyshevDistance(player.coords)
        if (distance == 0 || distance == 1 && isType(BRIDGE_GUARD)) return true
        val ahead = xOff * facingDirection.xOff + zOff * facingDirection.zOff
        val aside = xOff * facingDirection.zOff - zOff * facingDirection.xOff
        return ahead > abs(aside)
    }

    /** Teleporting players already got away. */
    private val Player.isSuspicious: Boolean
        get() = isSmuggling && !isDelayed

    private fun Npc.watchBridge() {
        if (isType(BRIDGE_GUARD)) faceDirection(BRIDGE_DIRECTIONS[coords] ?: return)
    }

    private fun ProtectedAccess.getCaught() {
        if (!player.isSmuggling) return
        stopAction()
        player.loseArtefact()
        // UNVERIFIED: the message and the exact tile, the wiki only says near the general store.
        mes("You've been caught! The guards confiscate your artefact.")
        telejump(GENERAL_STORE, TeleportType.Exempt)
    }

    private companion object {
        const val CAUGHT_QUEUE = "queue.stealing_artefacts_caught"
        const val BRIDGE_GUARD = "npc.piscarilius_patrolman_idle"
        const val SIGHT_RANGE = 3
        val PATROLS =
            listOf(
                "npc.piscarilius_patrolman_n_1",
                "npc.piscarilius_patrolman_n_2",
                "npc.piscarilius_patrolman_n_3",
                "npc.piscarilius_patrolman_nw_1",
                "npc.piscarilius_patrolman_nw_2",
                "npc.piscarilius_patrolman_s_1",
                "npc.piscarilius_patrolman_sw_1",
            )
        val BRIDGE_DIRECTIONS =
            mapOf(
                CoordGrid(1777, 3746) to Direction.West,
                CoordGrid(1780, 3731) to Direction.SouthEast,
            )
        val GENERAL_STORE = CoordGrid(1808, 3732)
    }
}

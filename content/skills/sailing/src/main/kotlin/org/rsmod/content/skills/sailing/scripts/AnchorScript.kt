package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.skills.sailing.AnchorKind
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatAnchor
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatMoveMode
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * - Drop: the player turns to it, "You drop the anchor, bringing the boat to a stop.", the drop
 *   animations on the player and the anchor, and 4 ticks later the lowered anchor.
 * - Raise: the same with the pull animations, and 3 ticks later the raised anchor.
 * - Used again before its loc has changed: "That anchor is already in use!" a tick later.
 * - While it's down the boat doesn't move, whatever the sails. 10 ticks after the sails are set,
 *   once a login: "Trying to move the boat? Don't forget to weigh anchor!", and the
 *   `sailing_boat_anchor_reminder` varbit is set.
 * The anchor stays down with the boat (see [BoatAnchor]).
 */
class AnchorScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val clock: MapClock,
) : PluginScript() {
    /** Anchors whose loc is about to change, by boat. */
    private val swaps = HashMap<Boat, Swap>()

    /** How long each anchored boat has had its sails set. */
    private val sailing = HashMap<Boat, Int>()

    /** Players reminded to weigh anchor since they logged in. */
    private val reminded = HashSet<Player>()

    override fun ScriptContext.startup() {
        for (kind in BoatAnchor.KINDS) {
            onOp(kind.raised, DROP) { drop(it, kind) }
            onOp(kind.lowered, RAISE) { raise(it, kind) }
        }
        onEvent<GameLifecycle.StartCycle> { cycle() }
        onPlayerLogout { reminded -= player }
    }

    private fun ScriptContext.onOp(loc: String, op: String, action: suspend ProtectedAccess.(BoundLocInfo) -> Unit) {
        val type = checkNotNull(ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)))
        val index = (0 until OP_COUNT).first { type.actions.getOpOrNull(it).equals(op, ignoreCase = true) } + 1
        when (index) {
            1 -> onOpLoc1(loc) { action(it.loc) }
            2 -> onOpLoc2(loc) { action(it.loc) }
            3 -> onOpLoc3(loc) { action(it.loc) }
            4 -> onOpLoc4(loc) { action(it.loc) }
            else -> onOpLoc5(loc) { action(it.loc) }
        }
    }

    private suspend fun ProtectedAccess.drop(loc: BoundLocInfo, kind: AnchorKind) {
        val boat = clicked(loc, down = true) ?: return
        boat.motion.anchored = true
        boat.motion.velocity = 0
        mes(DROPPED)
        anim(kind.playerDrop)
        animateAnchor(boat, loc, kind.drop)
        swaps[boat] = Swap(player, loc, clock.cycle + LOWERED_TICKS)
    }

    private suspend fun ProtectedAccess.raise(loc: BoundLocInfo, kind: AnchorKind) {
        val boat = clicked(loc, down = false) ?: return
        boat.motion.anchored = false
        mes(RAISED)
        anim(kind.playerPull)
        animateAnchor(boat, loc, kind.pull)
        swaps[boat] = Swap(player, loc, clock.cycle + RAISED_TICKS)
    }

    /**
     * The boat whose anchor [loc] is, turning the player to it and setting it [down]; or null when
     * it isn't on the boat aboard, or once it has said the anchor is in use.
     */
    private suspend fun ProtectedAccess.clicked(loc: BoundLocInfo, down: Boolean): Boat? {
        val boat = boats.boatAboard(player) ?: return null
        if (BoatFacilities.hotspotAt(boat.type, tileOf(boat, loc)) == null) {
            return null
        }
        SailingScript.leaveHelm(player, boat)
        faceSquare(loc.coords)
        if (boat in swaps || BoatAnchor.isDown(boat.owner, boat.slot) == down) {
            delay(IN_USE_TICKS)
            mes(IN_USE)
            return null
        }
        BoatAnchor.setDown(boat.owner, boat.slot, down)
        return boat
    }

    /** The anchor's own animation, on the deck where everyone aboard or nearby sees it. */
    private fun animateAnchor(boat: Boat, loc: BoundLocInfo, seq: String) {
        val tile = tileOf(boat, loc)
        BoatDeck.animate(boat, seq) { it.x == tile.x && it.z == tile.z && it.id == loc.id }
    }

    private fun cycle() {
        swapLocs()
        remind()
    }

    /** Swaps each anchor's loc once its animation is done, if the player is still aboard. */
    private fun swapLocs() {
        val due = swaps.filterValues { it.at <= clock.cycle }
        for ((boat, swap) in due) {
            swaps -= boat
            if (boats.boatAboard(swap.player) !== boat || boat !in boats.all) {
                continue
            }
            val hotspot = BoatFacilities.hotspotAt(boat.type, tileOf(boat, swap.loc)) ?: continue
            val spec = BoatFacilities.hotspotLoc(boat.owner, boat.slot, boat.type, hotspot.id, shipyard = false)
            val tile = hotspot.tile
            boats.setDeckLoc(boat, tile.x, tile.z, boat.type.deckLevel, spec)
        }
    }

    /** Setting sail while anchored: once a login, the reminder 10 ticks later. */
    private fun remind() {
        sailing.keys.retainAll(boats.all.toSet())
        for (boat in boats.all) {
            if (!boat.motion.anchored || boat.motion.moveMode == BoatMoveMode.Stopped) {
                sailing -= boat
                continue
            }
            val ticks = (sailing[boat] ?: 0) + 1
            sailing[boat] = ticks
            val player = boat.helmPlayer ?: boat.owner
            if (ticks == REMINDER_TICKS && player !in reminded) {
                reminded += player
                player.mes(REMINDER)
                player.setVarbit(VARBIT_REMINDER, 1)
            }
        }
    }

    private fun tileOf(boat: Boat, loc: BoundLocInfo): DeckTile =
        DeckTile(loc.coords.x - boat.deckBase.x, loc.coords.z - boat.deckBase.z)

    private data class Swap(val player: Player, val loc: BoundLocInfo, val at: Int)

    companion object {
        const val DROP = "Drop"
        const val RAISE = "Raise"
        const val OP_COUNT = 5
        const val LOWERED_TICKS = 4
        const val RAISED_TICKS = 3
        const val IN_USE_TICKS = 1
        const val REMINDER_TICKS = 10
        const val VARBIT_REMINDER = "varbit.sailing_boat_anchor_reminder"

        const val DROPPED = "You drop the anchor, bringing the boat to a stop."
        const val RAISED = "You raise the anchor, allowing the boat to move."
        const val IN_USE = "That anchor is already in use!"
        const val REMINDER = "Trying to move the boat? Don't forget to weigh anchor!"
    }
}

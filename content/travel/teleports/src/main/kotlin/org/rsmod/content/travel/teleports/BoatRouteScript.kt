package org.rsmod.content.travel.teleports

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc2
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.table.TeleportRouteRow
import org.rsmod.content.travel.teleports.RouteTravel.ride
import org.rsmod.content.travel.teleports.TravelRequirements.canReach
import org.rsmod.content.travel.teleports.TravelRequirements.checkReach
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Boats, ferries and rowboats from `dbtable.teleport_route`: each row is one op of an npc or loc,
 * where it is used from and where it lands. The rows of the op that start near the player are the
 * choices; one choice sails straight away, several open a list.
 */
class BoatRouteScript @Inject constructor(private val music: MusicPlayer) : PluginScript() {
    override fun ScriptContext.startup() {
        val byTarget = TeleportRouteRow.all().groupBy { it.target() to it.op }
        for ((key, routes) in byTarget) {
            val (target, op) = key
            if (target.startsWith("npc.")) {
                onNpcOp(target, op) { sail(routes) }
            } else {
                onLocOp(target, op) { sail(routes) }
            }
        }
        onOpLoc1("loc.brimhavenshipplank_off") { disembark(ARDOUGNE_DOCK) }
    }

    private suspend fun ProtectedAccess.sail(routes: List<TeleportRouteRow>) {
        val here = routes.filter { it.origin.chebyshevDistance(coords) <= NEARBY }
        if (here.isEmpty()) {
            mes("Nothing sails from here.")
            return
        }
        val open = here.filter { canReach(it.destination()) }
        if (open.isEmpty()) {
            checkReach(here.first().destination())
            return
        }
        val route = if (open.size == 1) open.single() else choose(open) ?: return
        if (actionDelay > mapClock) {
            return
        }
        var fare = route.fare
        if (fare > 0 && route.karamjaGlovesDiscount && hasKaramjaGloves()) {
            fare /= 2
        }
        if (inv.count("obj.coins") < fare) {
            // UNVERIFIED: short-fare message for the right-click op (guess)
            mes("You do not have enough coins to pay passage, you need $fare.")
            return
        }
        if (fare > 0) {
            if (!invDel(inv, "obj.coins", fare, ignoreVirtualStorage = true).success) {
                return
            }
            val payee = route.payee
            // A named payee's message must reach the client before the tracking varp.
            if (payee != null) {
                // UNVERIFIED: payment wording at the discounted fare (wiki description)
                mes("You pay $payee $fare coins.")
            }
            vars["varp.tracking_coins_lost"] += fare
            if (payee == null) {
                mes("You pay the boarding charge of $fare coins.")
            }
        }
        if (route.landsOnDeck) {
            sailToDeck(route)
        } else {
            ride(route.destination(), DEPART_MESSAGE)
        }
    }

    private suspend fun ProtectedAccess.sailToDeck(route: TeleportRouteRow) {
        ifClose()
        actionDelay = mapClock + VOYAGE_TICKS + DECK_TICKS
        player.afterInventoryUpdates {
            midiSong("midi.silence")
            player.midiJingle(VOYAGE_JINGLE, lengthMillis = VOYAGE_JINGLE_MILLIS)
            fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
             clearHealthHud()
        }
        delay(VOYAGE_TICKS)
        mes("You board the ship and sail to ${route.name}.")
        telejump(route.destination)
        delay(DECK_TICKS)
        fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        clearHealthHud()
        music.resume(player)
        closeFadeOverlay(cycles = 2)
    }

    private suspend fun ProtectedAccess.disembark(dock: CoordGrid) {
        arriveDelay()
        telejump(dock)
    }

    private fun ProtectedAccess.hasKaramjaGloves(): Boolean =
        worn.count("obj.atjun_gloves_easy") > 0 ||
            worn.count("obj.atjun_gloves_med") > 0 ||
            worn.count("obj.atjun_gloves_hard") > 0 ||
            worn.count("obj.atjun_gloves_elite") > 0

    private fun TeleportRouteRow.destination(): TeleportDestination =
        TeleportDestination(name, destination, wilderness = false, quests = listOfNotNull(quests))

    private suspend fun ProtectedAccess.choose(routes: List<TeleportRouteRow>): TeleportRouteRow? {
        val labels =
            routes.map { route ->
                val clash = routes.count { it.name == route.name } > 1
                if (clash) "${route.name} (${route.destination.x}, ${route.destination.z})"
                else route.name
            }
        val picked = menu(MENU_TITLE, hotkeys = true, choices = labels + CANCEL)
        return routes.getOrNull(picked)
    }

    private fun TeleportRouteRow.target(): String =
        npc?.let { RSCM.getReverseMapping(RSCMType.NPC, it.id) }
            ?: RSCM.getReverseMapping(RSCMType.LOC, checkNotNull(loc) { "Route $rowId" }.id)

    private fun ScriptContext.onNpcOp(
        npc: String,
        op: Int,
        action: suspend ProtectedAccess.() -> Unit,
    ) {
        when (op) {
            1 -> onOpNpc1(npc) { action() }
            2 -> onOpNpc2(npc) { action() }
            3 -> onOpNpc3(npc) { action() }
            4 -> onOpNpc4(npc) { action() }
            5 -> onOpNpc5(npc) { action() }
        }
    }

    private fun ScriptContext.onLocOp(
        loc: String,
        op: Int,
        action: suspend ProtectedAccess.() -> Unit,
    ) {
        when (op) {
            1 -> onOpLoc1(loc) { action() }
            2 -> onOpLoc2(loc) { action() }
            3 -> onOpLoc3(loc) { action() }
            4 -> onOpLoc4(loc) { action() }
            5 -> onOpLoc5(loc) { action() }
        }
    }

    private companion object {
        private const val NEARBY = 20
        private const val MENU_TITLE = "Where would you like to go?"
        private const val CANCEL = "Cancel"
        private const val DEPART_MESSAGE = "You set off across the water."
        private const val VOYAGE_JINGLE = "jingle.sailing_journey_short"
        private const val VOYAGE_JINGLE_MILLIS = 4_500
        private const val VOYAGE_TICKS = 3
        private const val DECK_TICKS = 2
        private const val FADE_CYCLES = 50
        private val ARDOUGNE_DOCK = CoordGrid(2683, 3266, 0)
    }
}

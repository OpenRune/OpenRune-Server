package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.input.ResumePNameDialogInput
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.player.ui.ifSetAnim
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.PohInstance.Companion.hasAnyRoom
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PohBoard
@Inject
constructor(
    private val adverts: PohAdverts,
    private val pohInstance: PohInstance,
    private val playerList: PlayerList,
) : PluginScript() {
    private var Player.boardLocation: Int by intVarBit("varbit.poh_board_last_loc")
    private var Player.nextRefresh: Int by intVarp("varp.poh_board_next_refresh")

    private val hourglassAnim =
        ServerCacheManager.getAnim("seq.sandtimer_30secs".asRSCM(RSCMType.SEQ))

    private val addLineScript =
        "clientscript.[clientscript,poh_board_addline]".asRSCM(RSCMType.CLIENTSCRIPT)
    private val validateNameScript =
        "clientscript.[clientscript,poh_board_validate_name]".asRSCM(RSCMType.CLIENTSCRIPT)

    override fun ScriptContext.startup() {
        for (location in PohHouseLocations.all) {
            onProtectedEvent<LocEvents.Op1>(location.board.id) { openBoard(location.locationId) }
            onProtectedEvent<LocEvents.Op2>(location.board.id) { addOrRemoveAdvert() }
            onProtectedEvent<LocEvents.Op3>(location.board.id) { visitLast(location.locationId) }
        }

        onIfModalButton("component.poh_board:button") {
            val location = player.boardLocation
            visit(pauseNameDialog(), location)
        }
        onIfModalButton("component.poh_board:refresh_button") { refresh() }
        onIfModalButton("component.poh_board:addremove") {
            val location = player.boardLocation
            ifClose()
            addOrRemoveAdvert()
            openBoard(location)
        }
        onIfClose("interface.poh_board") {
            player.clearSoftTimer(REFRESH_TIMER)
            player.boardLocation = 0
        }

        onPlayerSoftTimer(REFRESH_TIMER) {
            player.sendAdverts()
            player.ifSetAnim(HOURGLASS, null)
            player.ifSetAnim(HOURGLASS, hourglassAnim)
        }
        onPlayerSoftTimer(PohAdverts.TIMER) { adverts.check(player) }
        onPlayerLogout { if (adverts.isAdvertising(player)) adverts.remove(player) }
    }

    private fun ProtectedAccess.openBoard(location: Int) {
        player.boardLocation = location
        ifOpenMainModal("interface.poh_board")
        player.sendAdverts()
        player.ifSetAnim(HOURGLASS, hourglassAnim)
        ifSetEvents("component.poh_board:button", 1..MAX_ADVERTS, IfEvent.Op1)
        player.softTimer(REFRESH_TIMER, REFRESH_TICKS)
    }

    private fun ProtectedAccess.refresh() {
        if (mapClock < player.nextRefresh) {
            mes("Please wait a bit before doing that.")
            return
        }
        player.nextRefresh = mapClock + REFRESH_COOLDOWN_TICKS
        player.sendAdverts()
        player.ifSetAnim(HOURGLASS, hourglassAnim)
    }

    /** The client only redraws the list when it was sent all of its lines, the empty ones too. */
    private fun Player.sendAdverts() {
        val lines = adverts.lines()
        for (index in 0 until MAX_ADVERTS) {
            runClientScript(addLineScript, index + 1, lines.getOrElse(index) { "" }, boardLocation)
        }
    }

    private suspend fun ProtectedAccess.addOrRemoveAdvert() {
        if (adverts.isAdvertising(player)) {
            if (choice2("Yes.", true, "No.", false, title = "Remove your advert?")) {
                adverts.remove(player)
            }
            return
        }
        val refusal = advertRefusal()
        if (refusal != null) {
            mesbox(refusal)
            return
        }
        if (!choice2("Yes.", true, "No.", false, title = "Advertise your house on the board?")) {
            return
        }
        adverts.add(player)
        mesbox(
            "Your house is now being advertised on the noticeboard for the next " +
                "${PohAdverts.ADVERT_MINUTES} minutes. If your house is closed or you log off, " +
                "your advert will be removed."
        )
    }

    private fun ProtectedAccess.advertRefusal(): String? {
        val wait = adverts.minutesToWait(player)
        return when {
            // UNVERIFIED: wording of the first two
            !hasAnyRoom(player) -> "You don't own a house to advertise."
            player.baseConstructionLvl < ADVERT_LEVEL ->
                "You need a Construction level of $ADVERT_LEVEL to advertise your house."
            wait > 0 ->
                "You can only advertise once every ${PohAdverts.ADVERT_MINUTES} minutes. You " +
                    "have $wait minutes(s) before you can advertise again."
            else -> null
        }
    }

    private suspend fun ProtectedAccess.visitLast(location: Int) {
        val name = player.attr[PohInstance.LAST_VISITED_ATTR]
        if (name == null) {
            // UNVERIFIED: wording
            mes("You haven't visited anyone yet.")
            return
        }
        player.runClientScript(validateNameScript, name)
        visit(pauseNameDialog(), location)
    }

    private suspend fun ProtectedAccess.visit(input: ResumePNameDialogInput, location: Int) {
        val found = input.result as? ResumePNameDialogInput.Result.SameWorld
        val host = found?.uid?.resolve(playerList)
        if (host == null) {
            mes("Could not find a player with that name.")
            return
        }
        with(pohInstance) { visitHouse(host, location) }
    }

    private companion object {
        private const val MAX_ADVERTS = 200
        private const val ADVERT_LEVEL = 50

        private const val REFRESH_TIMER = "timer.poh_board_refresh"
        private const val REFRESH_TICKS = 50

        // UNVERIFIED: a second click was still refused after 82 ticks.
        private const val REFRESH_COOLDOWN_TICKS = 100

        private const val HOURGLASS = "component.poh_board:hourglass"
    }
}

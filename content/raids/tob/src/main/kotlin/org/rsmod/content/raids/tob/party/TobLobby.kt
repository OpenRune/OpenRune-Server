package org.rsmod.content.raids.tob.party

import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.game.entity.Player

private var Player.partyStatus by intVarBit("varbit.tob_client_partystatus")
private var Player.partyController by intVarp("varp.tob_mycontroller")

/** What Ver Sinhaza's HUD and the notice board show about a player's party (tsps `Lobby`). */
@Singleton
class TobLobby @Inject constructor(private val parties: TobParties) {
    val preferredModes: MutableMap<Player, TobMode> = IdentityHashMap()

    fun create(leader: Player, now: Int): RaidParty<TobPartySettings>? {
        val mode = preferredModes[leader] ?: TobMode.Normal
        val party = parties.create(leader, TobPartySettings(mode = mode), now) ?: return null
        markInParty(leader)
        refreshLobbyHud(party)
        return party
    }

    fun markInParty(player: Player) {
        player.partyController = IN_PARTY
        player.partyStatus = STATUS_IN_PARTY
    }

    fun markInRaid(player: Player) {
        player.partyController = IN_RAID
        player.partyStatus = STATUS_IN_RAID
    }

    fun wasInRaid(player: Player): Boolean = player.partyController == IN_RAID

    fun markNotInParty(player: Player) {
        player.partyController = NOT_IN_PARTY
        player.partyStatus = STATUS_NONE
    }

    fun sync(player: Player) {
        if (parties.partyOf(player) != null) markInParty(player) else markNotInParty(player)
    }

    /** Takes [player] out of any party or application, telling whoever is left. */
    fun leave(player: Player): Boolean {
        parties.withdraw(player)?.let { refreshViewers(it, exclude = player) }
        val left = parties.onLogout(player) ?: return false
        markNotInParty(player)
        sendLobbyHud(player)
        if (left.disbanded) {
            for (applicant in left.released) refreshDetails(applicant)
        } else {
            refreshLobbyHud(left.party)
            refreshViewers(left.party, exclude = player)
        }
        return true
    }

    fun disband(party: RaidParty<TobPartySettings>, message: String? = null) {
        val applicants = party.applicants.toList()
        for (member in parties.disband(party)) {
            markNotInParty(member)
            if (message != null) member.mes(message)
            sendLobbyHud(member)
            refreshDetails(member)
        }
        for (applicant in applicants) refreshDetails(applicant)
    }

    fun sendLobbyHud(player: Player) {
        if (!player.ui.containsOverlay(HUD_INTERFACE)) return
        val names = parties.partyOf(player)?.members?.map { it.displayName }.orEmpty()
        val lines = List(TobParties.MAX_MEMBERS) { names.getOrNull(it) ?: EMPTY_NAME }
        player.ifSetText(HUD_NAMES, TobPartyFormat.hudNames(lines))
    }

    fun refreshLobbyHud(party: RaidParty<TobPartySettings>) {
        for (member in party.members) sendLobbyHud(member)
    }

    fun refreshViewers(party: RaidParty<TobPartySettings>, exclude: Player? = null) {
        for (viewer in party.members + party.applicants) {
            if (viewer !== exclude) refreshDetails(viewer)
        }
    }

    fun refreshDetails(viewer: Player) {
        if (!viewer.ui.containsModal(DETAILS_INTERFACE)) return
        val coroutine = viewer.activeCoroutine ?: return
        if (!coroutine.isAwaiting(ResumePauseButtonInput::class)) return
        viewer.resumeActiveCoroutine(ResumePauseButtonInput(DETAILS_BUTTONS, REFRESH))
    }

    companion object {
        const val HUD_INTERFACE = "interface.tob_hud"
        const val HUD_NAMES = "component.tob_hud:names"
        const val DETAILS_INTERFACE = "interface.tob_partydetails"
        const val DETAILS_BUTTONS = "component.tob_partydetails:universe"
        const val REFRESH = 1
        private const val EMPTY_NAME = "-"

        private const val NOT_IN_PARTY = -1
        private const val IN_PARTY = 0
        private const val IN_RAID = 1
        private const val STATUS_NONE = 0
        private const val STATUS_IN_PARTY = 1
        private const val STATUS_IN_RAID = 2
    }
}

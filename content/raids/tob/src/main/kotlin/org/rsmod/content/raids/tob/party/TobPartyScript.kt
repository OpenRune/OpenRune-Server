package org.rsmod.content.raids.tob.party

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.content.raids.party.RaidPartyRegistry.ApplyResult
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TobPartyScript
@Inject
constructor(
    private val parties: TobParties,
    private val lobby: TobLobby,
    private val raids: TobRaids,
) : PluginScript() {
    private var Player.friendsOnly by intVarBit("varbit.tob_lobby_friends_filter")
    private var Player.usedNoticeBoard by intVarBit("varbit.tobquest_used_notice_board")

    private enum class Rights {
        CanApply,
        Member,
        Leader,
        Applicant,
        Blocked,
    }

    override fun ScriptContext.startup() {
        onOpLoc1("loc.tob_surface_notice_board") { openBoard() }
        onArea(LOBBY_AREA) { openLobbyHud() }
        onAreaExit(LOBBY_AREA) { exitLobby() }
        onEvent<SessionStateEvent.PrepareLogin> {
            if (lobby.wasInRaid(player)) player.coords = TobRoom.OUTSIDE
        }
        onPlayerLogin { lobby.markNotInParty(player) }
        onPlayerLogout {
            lobby.preferredModes.remove(player)
            if (raids.of(player) == null) lobby.leave(player)
        }
    }

    private suspend fun ProtectedAccess.openBoard() {
        if (player.usedNoticeBoard == 0) introduce()
        val own = parties.partyOf(player)
        if (own == null) listLoop() else detailsLoop(own)
    }

    private suspend fun ProtectedAccess.introduce() {
        mesbox(
            "From this notice board, you can form or join a Theatre of Blood<br>raiding party. " +
                "The raid has three difficulty modes to select from. If<br>you're forming your own " +
                "party, you can pick what mode you want.<br>If you have limited raiding " +
                "experience, you'll likely want to start with<br>Entry Mode. Otherwise, you might " +
                "prefer Normal Mode."
        )
        val mode =
            choice2(
                "Not very experienced. I'll start with Entry Mode.",
                TobMode.Entry,
                "Quite experienced. I'll start with Normal Mode.",
                TobMode.Normal,
                title = "How experienced are you with raids?",
            )
        mesbox(
            "When you form a raiding party, it will be set to ${mode.label} Mode. If<br>you wish " +
                "to pick a different difficulty mode, you can do so at any<br>time from this " +
                "notice board."
        )
        player.usedNoticeBoard = 1
        lobby.preferredModes[player] = mode
    }

    internal suspend fun ProtectedAccess.openList() = listLoop()

    private suspend fun ProtectedAccess.listLoop() {
        while (true) {
            val listed = populateList()
            val input = pauseButton()
            ifClose()
            when (input.component) {
                LIST_CONTENTS ->
                    when (input.subcomponent) {
                        LIST_REFRESH -> continue
                        LIST_MY_PARTY -> {
                            val party = openOwnOrCreate() ?: continue
                            detailsLoop(party)
                            return
                        }
                        LIST_FILTER -> player.friendsOnly = if (player.friendsOnly == 0) 1 else 0
                    }
                LIST_ROWS -> {
                    val party = listed.getOrNull(input.subcomponent)
                    if (party == null || party !in parties.parties) {
                        mesbox(NO_LONGER_RECRUITING)
                        continue
                    }
                    detailsLoop(party)
                    return
                }
            }
        }
    }

    private fun ProtectedAccess.populateList(): List<RaidParty<TobPartySettings>> {
        ifOpenMainModal(LIST_INTERFACE, transparency = MODAL_TRANSPARENCY)
        val listed = parties.parties.take(TobParties.MAX_LISTED)
        val addLine = ADD_LINE.asRSCM(RSCMType.CLIENTSCRIPT)
        for (index in 0 until TobParties.MAX_LISTED) {
            val row = listed.getOrNull(index)?.let { row(it) }.orEmpty()
            player.runClientScript(addLine, index, row)
        }
        ifSetEvents(LIST_CONTENTS, 0..2, IfEvent.PauseButton)
        ifSetEvents(LIST_ROWS, 0 until TobParties.MAX_LISTED, IfEvent.PauseButton)
        return listed
    }

    private fun ProtectedAccess.row(party: RaidParty<TobPartySettings>): String {
        val names =
            party.members.map {
                if (it === player) "<col=ffffff>${it.displayName}</col>" else it.displayName
            }
        return TobPartyFormat.row(names, party.size, party.settings, mapClock - party.createdAt)
    }

    private fun ProtectedAccess.openOwnOrCreate(): RaidParty<TobPartySettings>? {
        parties.partyOf(player)?.let { return it }
        if (parties.appliedTo(player) != null) parties.withdraw(player)
        if (parties.isFull) {
            mes("The list of lobby parties is currently full. Please come back later.")
            return null
        }
        return lobby.create(player, mapClock)
    }

    private suspend fun ProtectedAccess.detailsLoop(party: RaidParty<TobPartySettings>) {
        while (party.leader != null) {
            openDetails(party)
            val input = pauseButton()
            ifClose()
            if (input.component != TobLobby.DETAILS_BUTTONS) continue
            when (val button = input.subcomponent) {
                BACK -> {
                    listLoop()
                    return
                }
                TobLobby.REFRESH -> continue
                UNBLOCK -> unblock(party)
                PREFERRED_SIZE -> setPreferredSize(party)
                PREFERRED_COMBAT -> setPreferredCombat(party)
                PRIMARY -> if (!primary(party)) return
                MODE -> selectMode(party)
                in MEMBER_ROWS -> if (!memberRow(party, button - MEMBER_ROWS.first)) return
                in ACCEPT_ROWS -> accept(party, button - ACCEPT_ROWS.first)
                in DECLINE_ROWS -> decline(party, button - DECLINE_ROWS.first)
            }
            lobby.refreshViewers(party, exclude = player)
        }
    }

    private fun ProtectedAccess.openDetails(party: RaidParty<TobPartySettings>) {
        ifOpenMainModal(TobLobby.DETAILS_INTERFACE, transparency = MODAL_TRANSPARENCY)
        val rights = rightsOf(player, party)
        player.runClientScript(RESET.asRSCM(RSCMType.CLIENTSCRIPT))
        val addMember = ADD_MEMBER.asRSCM(RSCMType.CLIENTSCRIPT)
        for (slot in 0 until TobParties.MAX_MEMBERS) {
            val text = party.members.getOrNull(slot)?.let { stats(it) }.orEmpty()
            player.runClientScript(addMember, rights.ordinal, text)
        }
        val addApplicant = ADD_APPLICANT.asRSCM(RSCMType.CLIENTSCRIPT)
        for (applicant in party.applicants) player.runClientScript(addApplicant, stats(applicant))
        val settings = party.settings
        player.runClientScript(
            MASTER_UPDATE.asRSCM(RSCMType.CLIENTSCRIPT),
            rights.ordinal,
            settings.preferredSize,
            settings.preferredCombat,
            settings.mode.index,
        )
        ifSetEvents(TobLobby.DETAILS_BUTTONS, 0 until DETAILS_BUTTON_COUNT, IfEvent.PauseButton)
    }

    private fun stats(member: Player): String =
        TobPartyFormat.member(
            name = member.displayName,
            combat = member.combatLevel,
            skills = SKILLS.map { member.statBase(it) },
            completions = member.vars[COMPLETIONS_VARP],
        )

    private fun rightsOf(player: Player, party: RaidParty<TobPartySettings>): Rights =
        when {
            party.isLeader(player) -> Rights.Leader
            party.isMember(player) -> Rights.Member
            party.isApplicant(player) -> Rights.Applicant
            party.isBlocked(player) -> Rights.Blocked
            else -> Rights.CanApply
        }

    private suspend fun ProtectedAccess.primary(party: RaidParty<TobPartySettings>): Boolean =
        when (rightsOf(player, party)) {
            Rights.CanApply -> applyTo(party)
            Rights.Member -> {
                leaveParty(party)
                false
            }
            Rights.Leader -> {
                lobby.disband(party, "Your party has disbanded.")
                false
            }
            Rights.Applicant -> {
                if (parties.withdraw(player) != null) {
                    mes("You have withdrawn your application to join the party.")
                }
                true
            }
            Rights.Blocked -> {
                mesbox("You have been declined by this party.")
                true
            }
        }

    private suspend fun ProtectedAccess.applyTo(party: RaidParty<TobPartySettings>): Boolean {
        val own = parties.partyOf(player)
        if (own != null) {
            mes("You cannot apply for this party if you're already in another one.")
            val quit =
                choice2(
                    "Stay in my existing party.",
                    false,
                    "Quit that one and apply to this one.",
                    true,
                    title = "You are already in a party.",
                )
            if (!quit) return true
            if (own.isLeader(player)) lobby.disband(own, "Your party has disbanded.")
            else leaveParty(own)
        }
        if (party.applicants.size >= TobParties.MAX_APPLICANTS) {
            mes("There are too many applicants for this party at the moment.")
            return true
        }
        when (parties.apply(player, party)) {
            ApplyResult.Applied -> Unit
            ApplyResult.AlreadyInParty -> mes("You are already in a party.")
            ApplyResult.NotListed,
            ApplyResult.Refused -> {
                mesbox(NO_LONGER_RECRUITING)
                return false
            }
        }
        return true
    }

    private fun ProtectedAccess.leaveParty(party: RaidParty<TobPartySettings>) {
        val name = party.leader?.displayName
        if (lobby.leave(player)) mes("You have left the party of $name.")
    }

    private fun ProtectedAccess.memberRow(party: RaidParty<TobPartySettings>, index: Int): Boolean {
        val target = party.members.getOrNull(index) ?: return true
        if (target === player) {
            if (party.isLeader(player)) lobby.disband(party, "Your party has disbanded.")
            else leaveParty(party)
            return false
        }
        if (!party.isLeader(player)) return true
        val left = parties.kick(party, target) ?: return true
        lobby.markNotInParty(target)
        lobby.sendLobbyHud(target)
        lobby.refreshDetails(target)
        lobby.refreshLobbyHud(left.party)
        target.mes("You have been removed from the party.")
        return true
    }

    private suspend fun ProtectedAccess.accept(party: RaidParty<TobPartySettings>, index: Int) {
        if (!party.isLeader(player)) return
        val target = party.applicants.getOrNull(index) ?: return
        if (party.isFull) {
            mes("Your raiding party is already full.")
            return
        }
        if (parties.partyOf(target) != null) {
            parties.withdraw(target)
            mesbox("${target.displayName} appears to have joined another party.")
            return
        }
        if (!parties.accept(party, target)) return
        lobby.markInParty(target)
        lobby.refreshLobbyHud(party)
        target.mes("Your application to the party of ${player.displayName} has been accepted.")
    }

    private fun ProtectedAccess.decline(party: RaidParty<TobPartySettings>, index: Int) {
        if (!party.isLeader(player)) return
        val target = party.applicants.getOrNull(index) ?: return
        if (!parties.decline(party, target)) return
        target.mes("Your application to the party of ${player.displayName} has been declined.")
        lobby.refreshDetails(target)
    }

    private fun ProtectedAccess.unblock(party: RaidParty<TobPartySettings>) {
        if (!party.isLeader(player)) return
        parties.unblockAll(party)
    }

    private suspend fun ProtectedAccess.setPreferredSize(party: RaidParty<TobPartySettings>) {
        if (!party.isLeader(player)) return
        val value = countDialog("Set a preferred party size (or 0 to clear it)")
        party.settings.preferredSize = value.coerceIn(0, TobPartySettings.MAX_SIZE)
    }

    private suspend fun ProtectedAccess.setPreferredCombat(party: RaidParty<TobPartySettings>) {
        if (!party.isLeader(player)) return
        val value = countDialog("Set a preferred combat level (or 0 to clear it)")
        party.settings.preferredCombat = value.coerceIn(0, TobPartySettings.MAX_COMBAT)
    }

    private suspend fun ProtectedAccess.selectMode(party: RaidParty<TobPartySettings>) {
        if (!party.isLeader(player)) return
        party.settings.mode =
            choice2(
                "Entry Mode.",
                TobMode.Entry,
                "Normal Mode.",
                TobMode.Normal,
                title = "Select a mode. Currently set to ${party.settings.mode.label} Mode.",
            )
    }

    private fun ProtectedAccess.openLobbyHud() {
        ifOpenOverlay(TobLobby.HUD_INTERFACE, LOBBY_TARGET)
        lobby.sync(player)
        lobby.sendLobbyHud(player)
    }

    private fun ProtectedAccess.exitLobby() {
        if (raids.of(player) != null) return
        ifCloseSub(TobLobby.HUD_INTERFACE)
        val party = parties.partyOf(player) ?: return
        if (party.locked || player.pendingLogout || player.loggingOut) return
        if (lobby.leave(player)) {
            mes("You have left the lobby, so you have been removed from your party.")
        }
    }

    private companion object {
        const val LOBBY_AREA = "area.tob_lobby"
        const val LOBBY_TARGET = "component.toplevel_osrs_stretch:overlay_atmosphere"
        const val LIST_INTERFACE = "interface.tob_partylist"
        const val LIST_CONTENTS = "component.tob_partylist:contents"
        const val LIST_ROWS = "component.tob_partylist:list"

        const val ADD_LINE = "clientscript.[clientscript,tob_partylist_addline]"
        const val RESET = "clientscript.[clientscript,script5239]"
        const val ADD_MEMBER = "clientscript.[clientscript,tob_partydetails_addmember]"
        const val ADD_APPLICANT = "clientscript.[clientscript,tob_partydetails_addapplicant]"
        const val MASTER_UPDATE = "clientscript.[clientscript,script2323]"
        const val COMPLETIONS_VARP = "varp.total_completed_theatreofblood"
        const val MODAL_TRANSPARENCY = -2

        const val LIST_REFRESH = 0
        const val LIST_MY_PARTY = 1
        const val LIST_FILTER = 2

        const val BACK = 0
        const val UNBLOCK = 2
        const val PREFERRED_SIZE = 3
        const val PREFERRED_COMBAT = 4
        const val PRIMARY = 5
        const val MODE = 6
        val MEMBER_ROWS = 7..11
        val ACCEPT_ROWS = 12..21
        val DECLINE_ROWS = 22..31
        const val DETAILS_BUTTON_COUNT = 32

        const val NO_LONGER_RECRUITING = "That party is no longer recruiting."
        val SKILLS =
            listOf(
                "stat.attack",
                "stat.strength",
                "stat.ranged",
                "stat.magic",
                "stat.defence",
                "stat.hitpoints",
                "stat.prayer",
            )
    }
}

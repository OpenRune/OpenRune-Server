package org.rsmod.content.raids.cox.party

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.raids.cox.layout.CoxLayoutPool
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxStage
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Mount Quidamortem: the recruiting board, the party page and the way in (tsps
 * `Lobby.ChambersOfXeric.js`, rsprox captures 820, 843, 3389).
 */
class CoxLobbyScript
@Inject
constructor(private val parties: CoxParties, private val raids: CoxRaids) : PluginScript() {
    private var Player.warned by intVarBit("varbit.raids_itemloss_warning")
    private var Player.lastScaling by intVarBit("varbit.raids_remember_last_scaling")
    private var Player.lastPartyType by intVarBit("varbit.raids_remember_last_partytype")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.raids_party_recruitment") { boardLoop() }
        onOpLoc1("loc.raids_entrance_steps") { enter() }
        onPlayerLogout { if (raids.of(player) == null) leaveParty(player, quiet = true) }
    }

    // ------------------------------------------------------------ the recruiting board

    private suspend fun ProtectedAccess.boardLoop() {
        while (true) {
            val listed = openBoard()
            val input = pauseButton()
            ifClose()
            when (input.component) {
                BOARD_BUTTONS ->
                    when (input.subcomponent) {
                        BOARD_REFRESH -> continue
                        BOARD_MAKE -> {
                            val party = parties.partyOf(player) ?: makeParty() ?: continue
                            partyLoop(party)
                            return
                        }
                    }
                BOARD_ROWS -> {
                    val party = listed.getOrNull(input.subcomponent)
                    if (party == null || party !in parties.parties) {
                        mesbox(NO_LONGER_RECRUITING)
                        continue
                    }
                    partyLoop(party)
                    return
                }
            }
        }
    }

    private fun ProtectedAccess.openBoard(): List<RaidParty<CoxPartySettings>> {
        VarPlayerIntMapSetter.set(player, HAS_PARTY, if (parties.partyOf(player) != null) 0 else -1)
        ifOpenMainModal(BOARD_INTERFACE, transparency = MODAL_TRANSPARENCY)
        val listed = parties.advertised()
        val addLine = BOARD_ROW.asRSCM(RSCMType.CLIENTSCRIPT)
        for (row in 0 until CoxParties.BOARD_ROWS) {
            val party = listed.getOrNull(row)
            player.runClientScript(addLine, row, party?.let { boardRow(it) }.orEmpty())
        }
        ifSetEvents(BOARD_BUTTONS, 0..1, IfEvent.PauseButton)
        ifSetEvents(BOARD_ROWS, 0 until CoxParties.BOARD_ROWS, IfEvent.PauseButton)
        return listed
    }

    /** raids_partylist_addline: name|members|size|combat|total|scaling|challenge|age. */
    private fun ProtectedAccess.boardRow(party: RaidParty<CoxPartySettings>): String {
        val settings = party.settings
        val leader = party.leader?.displayName.orEmpty()
        return listOf(
                "<col=ffffff>$leader</col>",
                party.size,
                settings.preferredSize,
                settings.preferredCombat,
                settings.preferredTotal,
                settings.scaling,
                if (settings.challenge) 1 else 0,
                mapClock - party.createdAt,
            )
            .joinToString("|")
    }

    /** rsprox capture 3389: a new party starts from the maker's remembered scaling and type. */
    private fun ProtectedAccess.makeParty(): RaidParty<CoxPartySettings>? {
        if (parties.appliedTo(player) != null) parties.withdraw(player)
        if (parties.isFull) {
            mes("The list of lobby parties is currently full. Please come back later.")
            return null
        }
        val remembered = player.lastPartyType
        val settings =
            CoxPartySettings(
                scaling = player.lastScaling,
                challenge = remembered == CHALLENGE_TYPE,
                pool =
                    if (remembered == CHALLENGE_TYPE) CoxLayoutPool.Full
                    else CoxLayoutPool.entries.getOrElse(remembered) { CoxLayoutPool.Small },
            )
        return parties.create(player, settings, mapClock)
    }

    // ------------------------------------------------------------ the party page

    private suspend fun ProtectedAccess.partyLoop(party: RaidParty<CoxPartySettings>) {
        while (true) {
            if (party !in parties.parties && !party.isMember(player)) {
                mesbox(NO_LONGER_RECRUITING)
                boardLoop()
                return
            }
            openParty(party)
            val input = pauseButton()
            ifClose()
            if (input.component != PARTY_BUTTONS) continue
            when (input.subcomponent) {
                JOIN_LEAVE -> if (!joinOrLeave(party)) return
                ADVERTISE -> toggleAdvert(party)
                DISBAND -> {
                    if (disband(party)) {
                        boardLoop()
                        return
                    }
                }
                REFRESH -> continue
                BACK -> {
                    boardLoop()
                    return
                }
                SIZE ->
                    preference(party, "Set a preferred party size (or 0 to clear it):", CoxParties.MAX_RAIDERS) {
                        preferredSize = it
                    }
                COMBAT ->
                    preference(party, "Set a preferred combat level (or 0 to clear it):", MAX_COMBAT) {
                        preferredCombat = it
                    }
                TOTAL ->
                    preference(party, "Set a preferred skill total (or 0 to clear it):", MAX_TOTAL) {
                        preferredTotal = it
                    }
                SCALING ->
                    preference(
                        party,
                        "Set the number of players to scale the raid by (or 0 to clear it):",
                        CoxParties.MAX_RAIDERS,
                    ) {
                        scaling = it
                    }
                CHALLENGE -> {
                    if (editable(party)) party.settings.challenge = !party.settings.challenge
                }
                LAYOUT -> chooseLayout(party)
            }
            remember(party)
            refreshViewers(party)
        }
    }

    private fun ProtectedAccess.openParty(party: RaidParty<CoxPartySettings>) {
        val settings = party.settings
        VarPlayerIntMapSetter.set(player, IS_LEADER, if (party.isLeader(player)) 1 else 0)
        ifOpenMainModal(PARTY_INTERFACE, transparency = MODAL_TRANSPARENCY)
        VarPlayerIntMapSetter.set(player, CHALLENGE_MODE, if (settings.challenge) 1 else 0)
        val addLine = PARTY_MEMBER.asRSCM(RSCMType.CLIENTSCRIPT)
        for (member in party.members) player.runClientScript(addLine, 0, memberLine(member, settings))
        val state =
            when {
                party.isLeader(player) -> STATE_LEADER
                party.isMember(player) -> STATE_MEMBER
                else -> STATE_OUTSIDER
            }
        val leader = party.leader?.displayName.orEmpty()
        player.runClientScript(
            PARTY_HEADER.asRSCM(RSCMType.CLIENTSCRIPT),
            "Raiding Party of $leader (${party.size})",
            state,
            if (settings.advertised) 1 else 0,
            ADVERTS_SHOWN,
        )
        ifSetEvents(PARTY_BUTTONS, 0..LAYOUT, IfEvent.PauseButton)
        VarPlayerIntMapSetter.set(player, PREFERRED_SIZE, settings.preferredSize)
        VarPlayerIntMapSetter.set(player, PREFERRED_COMBAT, settings.preferredCombat)
        VarPlayerIntMapSetter.set(player, PREFERRED_TOTAL, settings.preferredTotal)
        VarPlayerIntMapSetter.set(player, SCALING_VARBIT, settings.scaling)
        VarPlayerIntMapSetter.set(player, LAYOUT_POOL, settings.pool.ordinal)
    }

    /** raids_partydetails_addline: name|combat|total|kill count|23 levels|. */
    private fun memberLine(member: Player, settings: CoxPartySettings): String {
        val levels = PARTY_SKILLS.map { member.statBase(it) }
        val total = CoxRaids.TOTAL_SKILLS.sumOf { member.statBase(it) }
        val kills = member.vars[if (settings.challenge) CHALLENGE_KILLS else KILLS]
        return (listOf("<col=ffffff>${member.displayName}</col>", member.combatLevel, total, kills) +
                levels + "")
            .joinToString("|")
    }

    private suspend fun ProtectedAccess.joinOrLeave(party: RaidParty<CoxPartySettings>): Boolean {
        if (party.isMember(player)) {
            if (party.isLeader(player)) return true
            if (raids.of(player) != null) return true
            leaveParty(player, quiet = false)
            boardLoop()
            return false
        }
        val own = parties.partyOf(player)
        if (own != null) {
            mes("You need to leave your current party before joining another one.")
            return true
        }
        if (party.locked || raids.of(party)?.let { it.stage != CoxStage.Waiting } == true) {
            mesbox(NO_LONGER_RECRUITING)
            return true
        }
        if (party.isFull) {
            mes("That party is full.")
            return true
        }
        if (!parties.join(player, party)) mesbox(NO_LONGER_RECRUITING)
        return true
    }

    private fun ProtectedAccess.toggleAdvert(party: RaidParty<CoxPartySettings>) {
        if (!party.isLeader(player) || party.locked) return
        party.settings.advertised = !party.settings.advertised
    }

    private fun ProtectedAccess.disband(party: RaidParty<CoxPartySettings>): Boolean {
        if (!party.isLeader(player)) return false
        val raid = raids.of(party)
        if (raid != null && raid.stage != CoxStage.Waiting) {
            mes(EDIT_LOCKED)
            return false
        }
        val name = player.displayName
        mes("Your party has been disbanded.")
        val former = parties.disband(party)
        for (member in former) {
            if (member !== player) {
                member.mes("$name has disbanded the party.", ChatType.FriendsChatNotification)
                refreshDetails(member)
            }
        }
        if (raid != null) raids.destroy(raid, null)
        return true
    }

    private fun ProtectedAccess.editable(party: RaidParty<CoxPartySettings>): Boolean {
        if (!party.isLeader(player)) return false
        val raid = raids.of(party)
        if (party.locked || (raid != null && raid.stage != CoxStage.Waiting)) {
            mes(EDIT_LOCKED)
            return false
        }
        return true
    }

    private suspend fun ProtectedAccess.preference(
        party: RaidParty<CoxPartySettings>,
        title: String,
        max: Int,
        apply: CoxPartySettings.(Int) -> Unit,
    ) {
        if (!editable(party)) return
        val value = countDialog(title)
        if (!editable(party)) return
        party.settings.apply(value.coerceIn(0, max))
    }

    private suspend fun ProtectedAccess.chooseLayout(party: RaidParty<CoxPartySettings>) {
        if (!editable(party)) return
        val pool =
            choice3(
                CoxRaids.LAYOUT_NAMES[0],
                CoxLayoutPool.Small,
                CoxRaids.LAYOUT_NAMES[1],
                CoxLayoutPool.Large,
                CoxRaids.LAYOUT_NAMES[2],
                CoxLayoutPool.Full,
                title = "How large of a layout to generate?",
            )
        if (editable(party)) party.settings.pool = pool
    }

    /** rsprox capture 3389: the leader's next party starts from these; Challenge is type 3. */
    private fun ProtectedAccess.remember(party: RaidParty<CoxPartySettings>) {
        if (!party.isLeader(player)) return
        player.lastScaling = party.settings.scaling
        player.lastPartyType =
            if (party.settings.challenge) CHALLENGE_TYPE else party.settings.pool.ordinal
    }

    private fun refreshViewers(party: RaidParty<CoxPartySettings>) {
        for (member in party.members) refreshDetails(member)
    }

    private fun refreshDetails(viewer: Player) {
        if (!viewer.ui.containsModal(PARTY_INTERFACE)) return
        val coroutine = viewer.activeCoroutine ?: return
        if (!coroutine.isAwaiting(ResumePauseButtonInput::class)) return
        viewer.resumeActiveCoroutine(ResumePauseButtonInput(PARTY_BUTTONS, REFRESH))
    }

    private fun leaveParty(player: Player, quiet: Boolean) {
        parties.withdraw(player)
        val party = parties.partyOf(player) ?: return
        val leaderName = party.leader?.displayName
        val left = parties.leave(player) ?: return
        if (!quiet) player.mes("You have left the party of $leaderName.")
        if (left.disbanded) {
            raids.of(party)?.let { raids.destroy(it, null) }
            return
        }
        refreshViewers(left.party)
        raids.of(left.party)?.let { raids.refreshTabs(it) }
    }

    // ------------------------------------------------------------ the entrance

    private suspend fun ProtectedAccess.enter() {
        if (player.warned == 0) {
            mesbox(
                "WARNING!<br>Items left in a dungeon <col=ff0000>cannot</col> be retrieved.<br>" +
                    "Participants <col=ff0000>may be ejected</col> at any time.<br>Don't risk " +
                    "dropping items that you want to keep."
            )
            val accept =
                choice2("Accept warning and proceed.", true, "Cancel.", false, title = "Select an Option")
            if (!accept) return
            player.warned = 1
        }
        val party = parties.partyOf(player)
        if (party == null) {
            mes("You need to make a raid party first.")
            return
        }
        val refusal = raids.enter(player, party)
        if (refusal != null) mes(refusal)
    }

    private companion object {
        const val BOARD_INTERFACE = "interface.raids_lobby_partylist"
        const val BOARD_BUTTONS = "component.raids_lobby_partylist:contents"
        const val BOARD_ROWS = "component.raids_lobby_partylist:list"
        const val BOARD_ROW = "clientscript.[clientscript,raids_partylist_addline]"
        const val BOARD_REFRESH = 0
        const val BOARD_MAKE = 1

        const val PARTY_INTERFACE = "interface.raids_lobby_partydetails"
        const val PARTY_BUTTONS = "component.raids_lobby_partydetails:contents"
        const val PARTY_MEMBER = "clientscript.[clientscript,raids_partydetails_addline]"
        const val PARTY_HEADER = "clientscript.[clientscript,script1524]"

        const val JOIN_LEAVE = 0
        const val ADVERTISE = 1
        const val DISBAND = 2
        const val REFRESH = 3
        const val BACK = 4
        const val SIZE = 5
        const val COMBAT = 6
        const val TOTAL = 7
        const val SCALING = 8
        const val CHALLENGE = 9
        const val LAYOUT = 10

        const val STATE_OUTSIDER = 0
        const val STATE_MEMBER = 1
        const val STATE_LEADER = 2

        /** rsprox captures show fifteen adverts left; the daily allowance is not kept. */
        const val ADVERTS_SHOWN = 15
        const val CHALLENGE_TYPE = 3
        const val MAX_COMBAT = 126
        const val MAX_TOTAL = 99 * 23
        const val MODAL_TRANSPARENCY = -2

        const val HAS_PARTY = "varp.raids_party_groupholder"
        const val IS_LEADER = "varbit.raids_client_channelmember"
        const val CHALLENGE_MODE = "varbit.raids_challenge_mode"
        const val PREFERRED_SIZE = "varbit.raids_lobby_partysize"
        const val PREFERRED_COMBAT = "varbit.raids_lobby_mincombat"
        const val PREFERRED_TOTAL = "varbit.raids_lobby_minskilltotal"
        const val SCALING_VARBIT = "varbit.raids_scaling"
        const val LAYOUT_POOL = "varbit.raids_map_pool_selected"
        const val KILLS = "varp.total_completed_xericchambers"
        const val CHALLENGE_KILLS = "varp.total_completed_xericchambers_challenge"

        const val NO_LONGER_RECRUITING = "That party is no longer recruiting."
        const val EDIT_LOCKED =
            "Your party has already entered the chambers, you cannot edit the settings now."

        val PARTY_SKILLS =
            listOf(
                "stat.attack",
                "stat.strength",
                "stat.ranged",
                "stat.magic",
                "stat.defence",
                "stat.hitpoints",
                "stat.prayer",
                "stat.agility",
                "stat.herblore",
                "stat.thieving",
                "stat.crafting",
                "stat.runecrafting",
                "stat.mining",
                "stat.smithing",
                "stat.fishing",
                "stat.cooking",
                "stat.firemaking",
                "stat.woodcutting",
                "stat.fletching",
                "stat.slayer",
                "stat.farming",
                "stat.construction",
                "stat.hunter",
            )
    }
}

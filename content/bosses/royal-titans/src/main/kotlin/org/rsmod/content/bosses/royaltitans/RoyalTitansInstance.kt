package org.rsmod.content.bosses.royaltitans

import jakarta.inject.Inject
import org.rsmod.api.db.gateway.GameDbManager
import org.rsmod.api.db.gateway.model.GameDbResult
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.SessionState
import org.rsmod.api.net.central.CentralSocialService
import org.rsmod.api.net.central.OpenRuneCentralWorldLink
import org.rsmod.api.player.interact.LocInteractions
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.script.onApLoc2
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.table.MusicRow
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The Royal Titans arena, entered from the tunnel above the Giants' Plateau.
 *
 * Both titans are spawns of the copy itself, so every fresh run starts a dormant pair; they are
 * engaged only once a player is actually inside the arena.
 */
class RoyalTitansInstance
@Inject
constructor(
    registry: BossInstanceRegistry,
    private val encounter: RoyalTitansEncounter,
    private val locInteractions: LocInteractions,
    private val musicPlayer: MusicPlayer,
    private val playerList: PlayerList,
    private val social: CentralSocialService,
    private val db: GameDbManager,
) : InstanceScript(registry) {

    private var Player.dontAskAgain by boolVarp("varp.royal_titans_dontaskagain")

    override fun settingsRow(): String = SETTINGS_ROW

    override fun area(): InstanceArea = AREA

    override fun runsPreludeOnFreshRun(): Boolean = true

    override fun destroyWhenEmpty(): Boolean = true

    override fun recordsKillTime(player: Player): Boolean = false

    override fun bestTimeVarp(): String = BEST_TIME_VARP

    override fun ScriptContext.configure() {
        locInteractions.setApRange(ESCAPE_LOC_SYMBOL, ESCAPE_AP_RANGE)
        onEnterPrelude { result, enter ->
            val session =
                when (result) {
                    is InstanceManager.Result.Created -> result.session
                    is InstanceManager.Result.Joined -> result.session
                    else -> return@onEnterPrelude
                }
            val fresh = result.isFreshRun()
            enterPrelude(enter) {
                if (fresh) {
                    engageTitans(session, player)
                }
            }
        }
        onEnterObject { openEntryMenu() }
        // The entrance exposes Enter (op1), Join (op2) and Quick-start (op3). Op1 opens the menu
        // above; the other two skip straight to the action they name.
        onOpLoc2(ENTRANCE_LOC_SYMBOL) { joinFight() }
        onOpLoc3(ENTRANCE_LOC_SYMBOL) { quickStart() }
        // The arena tunnel exposes Inspect (op1) and Quick-escape (op2). The instance framework
        // routes op1 of an exit object to this override, so keep that option informational and
        // bind the leave flow to the Quick-escape option the client actually offers.
        onExitObject { inspectTunnel() }
        onApLoc1(ESCAPE_LOC_SYMBOL) { inspectTunnel() }
        onOpLoc2(ESCAPE_LOC_SYMBOL) { quickEscape() }
        onApLoc2(ESCAPE_LOC_SYMBOL) { quickEscape() }
    }

    private suspend fun ProtectedAccess.enterPrelude(
        enter: suspend ProtectedAccess.() -> Unit,
        onEntered: () -> Unit,
    ) {
        anim("seq.human_longcrawl")
        soundSynth(CRAWL_SOUND, loops = 2, delay = 4)
        fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, FADE_CLIENT_CYCLES)
        delay(1)
        minimapHideMap()
        delay(2)
        enter()
        onEntered()
        delay(1)
        minimapReset()
        closeFadeOverlay(cycles = 2)
        musicPlayer.unlockAndPlay(player, MusicRow.getRow(MUSIC))
    }

    private suspend fun ProtectedAccess.openEntryMenu() {
        if (manager.sessionForPlayer(player) != null) {
            mes("You are already inside an instance.")
            return
        }
        val pick =
            choice3(
                "Start a fight (Your friends will be able to join you).",
                1,
                "Join a fight.",
                2,
                "Do nothing.",
                3,
                title = "Select an option",
            )
        when (pick) {
            1 -> startFight()
            2 -> joinFight()
        }
    }

    private suspend fun ProtectedAccess.confirmEntry(): Boolean {
        if (player.dontAskAgain) {
            return true
        }
        startDialogue { mesbox(ENTRY_WARNING) }
        val confirm =
            choice3(
                "Yes.",
                1,
                "Yes, and don't ask again.",
                2,
                "No.",
                3,
                title = CONFIRM_TITLE,
            )
        return when (confirm) {
            2 -> {
                player.dontAskAgain = true
                true
            }
            3 -> false
            else -> true
        }
    }

    private suspend fun ProtectedAccess.startFight() {
        if (!confirmEntry()) {
            return
        }
        val spec = buildSpec()
        val result = manager.create(player, key, spec, InstanceAccess.Friends, worldClock.cycle)
        completeInstanceEntry(result)
    }

    private suspend fun ProtectedAccess.quickStart() {
        if (manager.sessionForPlayer(player) != null) {
            mes("You are already inside an instance.")
            return
        }
        startFight()
    }

    private suspend fun ProtectedAccess.joinFight() {
        if (manager.sessionForPlayer(player) != null) {
            mes("You are already inside an instance.")
            return
        }
        val name = nameDialogMode8(JOIN_PROMPT)
        if (name.isBlank()) {
            mes("No player name entered.")
            return
        }
        val trimmed = name.trim()
        val owner = findPlayerByName(trimmed)
        val session =
            owner?.uuid?.let { uuid ->
                manager.sessionsForKey(key).firstOrNull { it.owner == uuid }
            }
        if (owner == null || session == null) {
            mes("No fight found for '$trimmed'.")
            return
        }
        if (!isFriendOnOwnerList(owner, player)) {
            mes(NOT_FRIENDS_MESSAGE)
            return
        }
        if (manager.sessionForPlayer(player) != null) {
            mes("You are already inside an instance.")
            return
        }
        val currentOwner = findPlayerByName(trimmed)
        val currentSession =
            currentOwner?.uuid?.let { uuid ->
                manager.sessionsForKey(key).firstOrNull { it.owner == uuid }
            }
        if (currentOwner == null || currentSession == null) {
            mes("No fight found for '$trimmed'.")
            return
        }
        if (currentSession.state is SessionState.Grace) {
            mes("That fight has already ended.")
            return
        }
        if (currentSession.isFull()) {
            mes("That fight is full.")
            return
        }
        val uuid = player.uuid
        if (currentSession.occupants.isNotEmpty() && uuid != null && uuid in currentSession.departed) {
            mes("You cannot re-join a fight you have already left.")
            return
        }
        if (currentSession.occupants.isNotEmpty()) {
            val failure = ongoingFightJoinFailure(currentSession)
            if (failure != null) {
                mes(failure)
                return
            }
        }
        if (!confirmEntry()) {
            return
        }
        val lateJoinFailure = ongoingFightJoinFailure(currentSession)
        if (lateJoinFailure != null) {
            mes(lateJoinFailure)
            return
        }
        val result =
            manager.join(player, currentSession, worldClock.cycle, code = null, forceAccess = false)
        completeInstanceEntry(result)
    }

    private fun findPlayerByName(name: String): Player? =
        playerList.firstOrNull { it.uuid != null && nameMatches(it, name) }

    private fun nameMatches(player: Player, name: String): Boolean =
        matchesName(player.displayName, name) || matchesName(player.username, name)

    private suspend fun ProtectedAccess.isFriendOnOwnerList(
        owner: Player,
        player: Player,
    ): Boolean {
        if (owner.characterId <= 0) {
            return false
        }
        val response =
            arrayOfNulls<GameDbResult<OpenRuneCentralWorldLink.CentralSocialSnapshotResult>>(1)
        db.request(
            request = { social.socialSnapshot(owner.characterId) },
            response = { result -> response[0] = result },
        )
        var waited = 0
        while (response[0] == null && waited < FRIEND_LOOKUP_TIMEOUT_TICKS) {
            delay(1)
            waited++
        }
        val result =
            when (val completed = response[0]) {
                is GameDbResult.Ok -> completed.value
                else -> return false
            }
        val snapshot =
            when (result) {
                is OpenRuneCentralWorldLink.CentralSocialSnapshotResult.Ok -> result.snapshot
                is OpenRuneCentralWorldLink.CentralSocialSnapshotResult.Failed -> return false
            }
        val playerNames =
            listOf(player.displayName, player.username, player.previousDisplayName)
                .filter { it.isNotBlank() }
                .mapTo(mutableSetOf(), ::normaliseName)
        return snapshot.friends.any { friend ->
            listOf(friend.displayName, friend.previousDisplayName)
                .filterNotNull()
                .any { normaliseName(it) in playerNames }
        }
    }

    private fun matchesName(first: String, second: String): Boolean =
        normaliseName(first) == normaliseName(second)

    private fun normaliseName(name: String): String =
        name.trim().replace('_', ' ').lowercase()

    /** OSRS allows a late join until both titans have lost more than 25% of their health. */
    private fun ongoingFightJoinFailure(session: InstanceSession): String? {
        val npcs = manager.npcsForInstance(session.id)
        if (npcs.isEmpty()) return null
        val titans = npcs.filter { it.isType(FIRE_QUEEN) || it.isType(ICE_KING) }
        if (titans.isEmpty()) return "That fight has already ended."
        if (titans.none { it.hitpoints * 4 >= it.baseHitpointsLvl * 3 }) {
            return "You cannot join this fight; the Titans have already lost too much health."
        }
        return null
    }

    private suspend fun ProtectedAccess.quickEscape() {
        defaultLeaveFlow()
    }

    private fun ProtectedAccess.inspectTunnel() {
        mes(INSPECT_INFO)
    }

    private fun engageTitans(session: InstanceSession, player: Player) {
        val titans =
            manager
                .npcsForInstance(session.id)
                .filter { it.isType(FIRE_QUEEN) || it.isType(ICE_KING) }
        val queen = titans.firstOrNull { it.isType(FIRE_QUEEN) }
        val king = titans.firstOrNull { it.isType(ICE_KING) }
        if (queen == null || king == null) return
        encounter.start(session, queen, king, player)
    }

    private companion object {
        private const val SETTINGS_ROW = "dbrow.instance_royal_titans"
        private const val BEST_TIME_VARP = "varp.royal_titans_best_time"

        // The "In the Pits" music row. Its cache/midi id is 469, which is a different row
        // (a giant-lore dbrow); passing that id here throws while loading the music row and
        // took the server down on entry.
        private const val MUSIC = "dbrow.music_in_the_pits"
        private const val CRAWL_SOUND = "synth.climbing_loop"
        private const val JOIN_PROMPT =
            "Whose fight would you like to join? You must be on their friends' list."
        private const val CONFIRM_TITLE = "Are you sure you wish to proceed?"
        private const val NOT_FRIENDS_MESSAGE =
            "You must be on their friends' list to join their fight."
        private const val FRIEND_LOOKUP_TIMEOUT_TICKS = 100
        private const val FADE_CLEAR = 255
        private const val FADE_BLACK = 0
        private const val FADE_CLIENT_CYCLES = 50
        private const val ESCAPE_AP_RANGE = 40
        private const val ESCAPE_LOC_SYMBOL = "loc.royal_titans_exit"
        private const val ENTRANCE_LOC_SYMBOL = "loc.royal_titans_entrance"
        private const val INSPECT_INFO =
            "This tunnel leads out of the arena. Right-click it and select 'Quick-escape' to " +
                "leave the encounter."
        private const val ENTRY_WARNING =
            "You are about to begin an encounter with the Royal Titans. Dying<br>during this " +
                "encounter will not be considered a safe death. To leave,<br>you'll need to use " +
                "<col=ff0000>'Quick-escape'</col> via the tunnel or teleport out. Are<br>you " +
                "sure you wish to proceed?"

        private val FIRE_QUEEN = "npc.rt_fire_queen"
        private val ICE_KING = "npc.rt_ice_king"

        private val NPC_SPAWNS =
            listOf(
                InstanceNpc(FIRE_QUEEN, CoordGrid(2906, 9566)),
                InstanceNpc(ICE_KING, CoordGrid(2914, 9566)),
            )

        private val AREA =
            InstanceArea.copyRegions(
                centerRegionId = 11669,
                gridSize = 3,
                npcSpawns = NPC_SPAWNS,
            )
    }
}

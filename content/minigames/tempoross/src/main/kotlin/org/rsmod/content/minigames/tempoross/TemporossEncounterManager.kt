package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Locale
import org.rsmod.annotations.InternalApi
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.baseFishingLvl
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.player.ui.mesboxNp
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.MusicRow
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.AMBIENT
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.AMMO_CRATES
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.BOSS
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.CANNONEERS
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.FISHING_SPOTS
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.HOSTS
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants.SPIRIT_POOLS
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.map.Direction
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@Singleton
class TemporossEncounterManager
@Inject
constructor(
    private val instanceManager: InstanceManager,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val playerList: PlayerList,
    private val npcList: NpcList,
    private val musicPlayer: MusicPlayer,
    private val eventBus: EventBus,
    private val random: GameRandom,
    private val collision: CollisionFlagMap,
    private val mapClock: MapClock,
    private val environment: TemporossEnvironment,
    private val globalStats: TemporossGlobalStats,
    private val protectedAccess: ProtectedAccessLauncher,
) {
    private val spec: InstanceSpec by lazy {
        InstanceSpec(
            fee = 0,
            maxPlayers = TemporossConstants.MAX_PLAYERS,
            reclaimTicks = 0,
            graceTicks = 0,
            destroyWhenEmpty = false,
            area = TemporossConstants.arenaArea(),
            settingsRowId = 0,
        )
    }

    private val games = HashMap<InstanceId, TemporossEncounter>()

    private val pendingPointResets = HashMap<Long, Int>()

    private val pendingReturnDialogues = HashMap<Long, Int>()

    private val deckPlayers = LinkedHashSet<Long>()

    private val lobbyHud = LinkedHashSet<Long>()

    private var lobbyStartTick = -1

    private var lastCountdownBucket = -1

    private var nextPudiLineTick = 0

    private val recentWins = HashMap<Long, Int>()

    private val nomadMusic: MusicRow? by lazy {
        MusicRow.all().firstOrNull { it.midi.id == TemporossConstants.LOBBY_MIDI }
    }

    private val encounterMusic: MusicRow? by lazy {
        MusicRow.all().firstOrNull { it.midi.id == TemporossConstants.ENCOUNTER_MIDI }
    }

    private val castingOff = mutableListOf<CastOff>()

    private data class CastOff(val players: Set<Player>, val departTick: Int, val solo: Boolean)

    fun tick(currentTick: Int) {
        driveLobbyHud()
        driveLobby(currentTick)
        refreshLobbyHuds()
        driveLobbyAmbience(currentTick)
        driveCastOff(currentTick)
        driveGames(currentTick)
        tickPointResets(currentTick)
        tickReturnDialogues(currentTick)
        tickRecentWins(currentTick)
    }

    private fun tickPointResets(currentTick: Int) {
        if (pendingPointResets.isEmpty()) return
        val iterator = pendingPointResets.entries.iterator()
        while (iterator.hasNext()) {
            val (uuid, resetTick) = iterator.next()
            if (currentTick < resetTick) continue
            iterator.remove()
            val player = playerList.firstOrNull { it.uuid == uuid } ?: continue
            VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, 0)
        }
    }

    private fun tickReturnDialogues(currentTick: Int) {
        if (pendingReturnDialogues.isEmpty()) return
        val retry = mutableListOf<Long>()
        val iterator = pendingReturnDialogues.entries.iterator()
        while (iterator.hasNext()) {
            val (uuid, dialogueTick) = iterator.next()
            if (currentTick < dialogueTick) continue
            val player = playerList.firstOrNull { it.uuid == uuid }
            if (player == null) {
                iterator.remove()
                continue
            }
            if (player.ui.modals.isNotEmpty()) continue
            iterator.remove()
            val pudi = findLobbyHost(player)
            if (pudi != null) {
                val started =
                    protectedAccess.launch(player) {
                        startDialogue(pudi) {
                            chatNpc(neutral, TemporossConstants.ENRAGE_RETURN_LINE)
                            chatPlayer(neutral, "Aye aye, Cap'n!")
                        }
                    }
                if (!started) retry += uuid
            } else {
                player.mes(
                    "Captain Pudi|${TemporossConstants.ENRAGE_RETURN_LINE}",
                    ChatType.Dialogue,
                )
            }
        }
        for (uuid in retry) {
            pendingReturnDialogues[uuid] = currentTick + 1
        }
    }

    private fun findLobbyHost(player: Player): Npc? {
        val type = ServerCacheManager.getNpc(TemporossConstants.LOBBY_HOST.asRSCM(RSCMType.NPC))
            ?: return null
        return npcList.firstOrNull { npc ->
            npc.visType.id == type.id && npc.distanceTo(player) <= 10
        }
    }

    private fun tickRecentWins(currentTick: Int) {
        if (recentWins.isEmpty()) return
        val iterator = recentWins.entries.iterator()
        while (iterator.hasNext()) {
            if (currentTick > iterator.next().value) iterator.remove()
        }
    }

    fun isOnDeck(player: Player): Boolean = player.uuid?.let(deckPlayers::contains) == true

    fun isCastingOff(player: Player): Boolean =
        player.uuid?.let { id -> castingOff.any { cast -> cast.players.any { it.uuid == id } } } ==
            true

    fun boardDeck(player: Player, currentTick: Int) {
        val id = player.uuid ?: return
        if (isCastingOff(player) || instanceManager.sessionForPlayer(player) != null) return
        if (!TemporossConstants.isInLobbyArea(player.coords)) return
        if (player.baseFishingLvl < TemporossConstants.REQUIRED_FISHING_LEVEL) {
            lobbyNpc(TemporossConstants.LOBBY_HOST)?.say(
                "Sorry, it's pretty rough out there and you look like you could do with more " +
                    "experience.",
            )
            player.mes(
                "You need a Fishing level of ${TemporossConstants.REQUIRED_FISHING_LEVEL} to " +
                    "fight Tempoross.",
            )
            return
        }
        if (isOnDeck(player)) {
            player.coords = TemporossConstants.PIER_COORD
            deckPlayers.remove(id)
            if (deckPlayers.isEmpty()) {
                if (lobbyStartTick >= 0) {
                    sayLobbyAnnouncer(TemporossConstants.DUDI_CANCEL_LINE)
                }
                lobbyStartTick = -1
                lastCountdownBucket = -1
            }
            return
        }
        player.coords = TemporossConstants.DECK_COORD
        player.abortRoute()
        player.clearInteraction()
        if (deckPlayers.add(id) && lobbyStartTick < 0) {
            lobbyStartTick = currentTick
            lastCountdownBucket = 30
            player.mes("The mission will begin in the next 30 seconds...")
            sayLobbyAnnouncer(TemporossConstants.DUDI_BOARDING_LINE)
            player.soundSynth(TemporossConstants.SEA_BELL_SOUND)
        }
    }

    fun startSolo(player: Player, currentTick: Int) {
        if (isCastingOff(player) || instanceManager.sessionForPlayer(player) != null) return
        if (player.baseFishingLvl < TemporossConstants.REQUIRED_FISHING_LEVEL) {
            lobbyNpc(TemporossConstants.LOBBY_HOST)?.say(
                "Sorry, it's pretty rough out there and you look like you could do with more " +
                    "experience.",
            )
            player.mes(
                "You need a Fishing level of ${TemporossConstants.REQUIRED_FISHING_LEVEL} to " +
                    "fight Tempoross.",
            )
            return
        }
        player.coords = TemporossConstants.DECK_COORD
        player.abortRoute()
        player.clearInteraction()
        player.uuid?.let(deckPlayers::remove)
        beginCastOff(setOf(player), currentTick, solo = true)
    }

    fun gameForPlayer(player: Player): TemporossEncounter? {
        val session = instanceManager.sessionForPlayer(player) ?: return null
        if (session.key != TemporossConstants.INSTANCE_KEY) return null
        return games[session.id]
    }

    fun playersIn(game: TemporossEncounter): List<Player> =
        playerList.filter { instanceManager.sessionForPlayer(it)?.id == game.instanceId }

    fun debugEnrage(player: Player) {
        val session = instanceManager.sessionForPlayer(player) ?: return
        val game = games[session.id] ?: return
        enrage(session, game, mapClock.cycle)
    }

    fun debugWin(player: Player, points: Int, seconds: Int) {
        val session = instanceManager.sessionForPlayer(player) ?: return
        val game = games[session.id] ?: return
        val id = player.uuid ?: return
        val tick = mapClock.cycle
        val awarded = points.coerceIn(0, TemporossConstants.MAX_POINTS)
        game.points[id] = awarded
        VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, awarded)
        val durationTicks = (seconds.toLong() * 5 / 3).toInt().coerceAtLeast(1)
        game.startTick = tick - durationTicks
        win(session, game, tick)
    }

    fun consumeRecentWin(player: Player): Boolean {
        val id = player.uuid ?: return false
        val expireTick = recentWins.remove(id) ?: return false
        return mapClock.cycle <= expireTick
    }

    fun debugMoveFishingSpots(player: Player) {
        val game = gameForPlayer(player) ?: return
        val tick = mapClock.cycle + 1
        for (index in game.fishingSpotMoveTicks.indices) {
            game.fishingSpotMoveTicks[index] = 0
        }
        moveFishingSpots(game, tick)
    }

    fun debugSpawnSpecialSpot(player: Player) {
        val game = gameForPlayer(player) ?: return
        clearSpecialSpot(game)
        game.nextSpecialSpotTick = 0
        tickSpecialSpot(game, mapClock.cycle + 1)
    }

    fun forfeit(player: Player, currentTick: Int): CoordGrid {
        val session = instanceManager.sessionForPlayer(player)
        if (session == null || session.key != TemporossConstants.INSTANCE_KEY) {
            return TemporossConstants.RETURN_COORD
        }
        player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
        clearEncounterFish(player)
        games[session.id]?.let {
            it.points.remove(player.uuid)
            it.loaders.remove(player)
            player.uuid?.let(it.poolTicks::remove)
            environment.untether(it, player, false)
            environment.clearStun(it, player)
        }
        VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, 0)
        return instanceManager.leave(player, session, currentTick)
    }

    fun onPlayerLeave(player: Player, instanceId: InstanceId) {
        player.uuid?.let {
            lobbyHud.remove(it)
            deckPlayers.remove(it)
        }
        player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
        clearEncounterFish(player)
        games[instanceId]?.let { game ->
            game.points.remove(player.uuid)
            game.loaders.remove(player)
            player.uuid?.let(game.poolTicks::remove)
            environment.untether(game, player, false)
            environment.clearStun(game, player)
        }
    }

    fun isEnergyPhase(game: TemporossEncounter): Boolean =
        game.phase == TemporossPhase.ENERGY || game.phase == TemporossPhase.ENRAGED

    fun isVulnerable(game: TemporossEncounter): Boolean = game.phase == TemporossPhase.VULNERABLE

    fun isPlaying(game: TemporossEncounter): Boolean =
        game.phase == TemporossPhase.INTRO ||
            isEnergyPhase(game) ||
            isVulnerable(game)

    fun canAct(player: Player, game: TemporossEncounter): Boolean =
        gameForPlayer(player) === game && isPlaying(game)

    fun ownsNpc(game: TemporossEncounter, npc: Npc): Boolean =
        npc.isSlotAssigned && instanceManager.instanceForNpc(npc) == game.instanceId

    fun cannonIndex(game: TemporossEncounter, crate: Npc): Int? =
        game.crateNpcs.indexOfFirst { it === crate }.takeIf { it >= 0 }

    fun trackLoader(game: TemporossEncounter, player: Player, index: Int) {
        game.loaders[player] = TemporossLoader(index, player.currentMapClock, player.coords)
    }

    fun untrackLoader(game: TemporossEncounter, player: Player) {
        game.loaders.remove(player)
    }

    fun load(game: TemporossEncounter, index: Int, ammo: TemporossAmmo) {
        if (!isPlaying(game)) return
        val cannon = game.cannons[index]
        cannon.ammunition.addLast(ammo)
        updateCrateVisual(game, index)
    }

    fun drainEssence(game: TemporossEncounter, amount: Int) {
        if (!isVulnerable(game) || amount <= 0) return
        game.essence = (game.essence - amount).coerceAtLeast(0)
        refreshEssenceBar(game)
    }

    fun awardPoints(player: Player, game: TemporossEncounter, delta: Int) {
        if (gameForPlayer(player) !== game || !isPlaying(game)) return
        val id = player.uuid ?: return
        val before = TemporossConstants.guaranteedPermits(game.pointsFor(id))
        game.addPoints(id, delta)
        val after = TemporossConstants.guaranteedPermits(game.pointsFor(id))
        VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, game.pointsFor(id))
        if (after > before) {
            repeat(after - before) {
                player.mes("You have earned enough points for a reward permit.")
            }
        }
    }

    fun trackRepair(player: Player, game: TemporossEncounter) {
        game.statsFor(player).repairs += 1
    }

    fun trackDouse(player: Player, game: TemporossEncounter) {
        game.statsFor(player).douses += 1
    }

    fun trackCannonLoaded(player: Player, game: TemporossEncounter, index: Int) {
        game.statsFor(player).cannonsLoaded = game.statsFor(player).cannonsLoaded or (1 shl index)
    }

    fun refreshCrate(game: TemporossEncounter, index: Int) {
        updateCrateVisual(game, index)
    }

    private fun driveLobbyHud() {
        val active = HashSet<Long>()
        for (player in playerList) {
            player.uuid?.let(active::add)
        }
        lobbyHud.retainAll(active)
        for (player in playerList) {
            val id = player.uuid ?: continue
            val shouldShow =
                TemporossConstants.isInLobbyArea(player.coords) &&
                    !isCastingOff(player) &&
                    instanceManager.sessionForPlayer(player) == null
            if (shouldShow) {
                if (lobbyHud.add(id)) {
                    player.ifOpenOverlay(
                        TemporossConstants.LOBBY_HUD,
                        TemporossConstants.LOBBY_HUD_TARGET,
                        eventBus,
                    )
                    playMusic(player, nomadMusic)
                }
            } else if (lobbyHud.remove(id)) {
                player.ifCloseOverlay(TemporossConstants.LOBBY_HUD, eventBus)
            }
        }
    }

    private fun driveLobby(currentTick: Int) {
        if (lobbyStartTick < 0) return

        val iterator = deckPlayers.iterator()
        while (iterator.hasNext()) {
            val id = iterator.next()
            val player = playerList.firstOrNull { it.uuid == id }
            if (player == null || !TemporossConstants.isInLobbyArea(player.coords)) {
                iterator.remove()
                player?.ifCloseOverlay(TemporossConstants.LOBBY_HUD, eventBus)
            }
        }
        if (deckPlayers.isEmpty()) {
            if (lobbyStartTick >= 0) {
                sayLobbyAnnouncer(TemporossConstants.DUDI_CANCEL_LINE)
            }
            lobbyStartTick = -1
            lastCountdownBucket = -1
            return
        }

        val elapsed = currentTick - lobbyStartTick
        val ready =
            elapsed >= TemporossConstants.LOBBY_DURATION_TICKS ||
                deckPlayers.size >= TemporossConstants.MAX_PLAYERS
        if (ready) {
            beginCastOff(
                deckPlayers.mapNotNull { id -> playerList.firstOrNull { it.uuid == id } }.toSet(),
                currentTick,
                solo = false,
            )
            deckPlayers.clear()
            lobbyStartTick = -1
            lastCountdownBucket = -1
            return
        }

        val remaining =
            (lobbyStartTick + TemporossConstants.LOBBY_DURATION_TICKS - currentTick)
                .coerceAtLeast(0)
        val bucket = countdownBucket(remaining)
        if (bucket != lastCountdownBucket) {
            lastCountdownBucket = bucket
            if (bucket in 25..5) {
                sayLobbyAnnouncer("We'll set sail in the next $bucket seconds.")
            }
            if (bucket == 10) {
                for (id in deckPlayers) {
                    val player = playerList.firstOrNull { it.uuid == id } ?: continue
                    player.mes("The mission will begin in the next 10 seconds...")
                }
            }
        }
    }

    private fun refreshLobbyHuds() {
        for (id in lobbyHud) {
            val player = playerList.firstOrNull { it.uuid == id } ?: continue
            refreshLobbyHud(player)
        }
    }

    private fun refreshLobbyHud(player: Player) {
        val count = deckPlayers.size
        val next =
            if (lobbyStartTick < 0) {
                "Awaiting players"
            } else {
                val remaining =
                    (lobbyStartTick + TemporossConstants.LOBBY_DURATION_TICKS - mapClock.cycle)
                        .coerceAtLeast(0)
                "${countdownBucket(remaining)} seconds"
            }
        player.ifSetText(
            TemporossConstants.LOBBY_HUD_PLAYERS,
            "Players Ready<br><col=ffffff>${if (count == 0) "None" else count}</col>",
        )
        player.ifSetText(
            TemporossConstants.LOBBY_HUD_NEXT,
            "Next Departure<br><col=ffffff>$next</col>",
        )
    }

    private fun countdownBucket(remainingTicks: Int): Int {
        val seconds = remainingTicks * 3 / 5
        return ((seconds + 4) / 5 * 5).coerceIn(5, 30)
    }

    private fun driveLobbyAmbience(currentTick: Int) {
        if (currentTick < nextPudiLineTick) return
        nextPudiLineTick = currentTick + random.of(20, 40)
        if (lobbyStartTick >= 0 || deckPlayers.isNotEmpty() || castingOff.isNotEmpty()) return
        if (playerList.none { TemporossConstants.isInLobbyArea(it.coords) }) return
        val pudi = lobbyNpc(TemporossConstants.LOBBY_HOST) ?: return
        pudi.say(random.pick(TemporossConstants.PUDI_LOBBY_LINES))
    }

    private fun sayLobbyAnnouncer(text: String) {
        lobbyNpc(TemporossConstants.LOBBY_ANNOUNCER)?.say(text)
    }

    private fun lobbyNpc(type: String): Npc? = npcList.firstOrNull { it.isType(type) }

    private fun playMusic(player: Player, row: MusicRow?) {
        when {
            row == null -> Unit
            row.variable.isNotEmpty() -> musicPlayer.unlockAndPlay(player, row)
            else -> musicPlayer.play(player, row)
        }
    }

    private fun playDepartureMusic(player: Player) {
        player.midiSong(TemporossConstants.SAIL_MIDI)
        player.midiJingle(TemporossConstants.SAIL_JINGLE)
        player.midiSong(TemporossConstants.SAIL_MIDI, fadeOutSpeed = 50)
        player.soundSynth(TemporossConstants.SAIL_WAVE_SOUND, delay = 10)
    }

    private fun beginCastOff(players: Set<Player>, currentTick: Int, solo: Boolean) {
        val departing =
            players
                .filter { playerList.any { online -> online === it } }
                .filter { !isCastingOff(it) && instanceManager.sessionForPlayer(it) == null }
        if (departing.isEmpty()) return
        if (!solo) {
            sayLobbyAnnouncer(TemporossConstants.DUDI_DEPART_LINE)
        }
        for (player in departing) {
            player.uuid?.let {
                deckPlayers.remove(it)
                if (lobbyHud.remove(it)) {
                    player.ifCloseOverlay(TemporossConstants.LOBBY_HUD, eventBus)
                }
            }
            player.spam("The Spirit Anglers weigh anchor and sail you out to face Tempoross.")
            playDepartureMusic(player)
            Cinematic.fadeOverlay(
                player,
                startColour = 0,
                startTransparency = 255,
                endColour = 0,
                endTransparency = 0,
                clientDuration = 15,
                eventBus = eventBus,
            )
        }
        castingOff +=
            CastOff(
                departing.toSet(),
                currentTick + TemporossConstants.DEPART_FADE_TICKS,
                solo,
            )
    }

    private fun driveCastOff(currentTick: Int) {
        val ready = castingOff.filter { currentTick >= it.departTick }
        for (record in ready) {
            castingOff.remove(record)
            createArena(record.players, record.solo, currentTick)
        }
    }

    private fun createArena(departing: Set<Player>, solo: Boolean, currentTick: Int) {
        val present = departing.filter { candidate -> playerList.any { it === candidate } }
        if (present.isEmpty()) return

        val session =
            instanceManager.createServerOwned(
                key = TemporossConstants.INSTANCE_KEY,
                spec = spec,
                access = InstanceAccess.Private,
                currentTick = currentTick,
            )
                ?: run {
                    present.forEach {
                        it.mes("The storm is too fierce right now - try again shortly.")
                        it.uuid?.let(deckPlayers::remove)
                    }
                    return
                }

        var enter: CoordGrid? = null
        val joined = mutableListOf<Player>()
        for (player in present) {
            when (
                val result =
                    instanceManager.join(player, session, currentTick, forceAccess = true)
            ) {
                is InstanceManager.Result.Joined -> {
                    enter = result.enter
                    player.coords = result.enter
                    player.abortRoute()
                    player.clearInteraction()
                    instanceManager.finalizeEntry(player, session, currentTick)
                    joined += player
                }
                is InstanceManager.Result.Failed -> player.mes(result.reason)
                is InstanceManager.Result.Created -> Unit
            }
        }
        val enterCoord = enter
        if (enterCoord == null) {
            instanceManager.end(session)
            return
        }

        val game = TemporossEncounter(session.id)
        game.solo = solo
        game.startTick = currentTick
        game.introEndTick = currentTick + TemporossConstants.INTRO_TICKS
        game.startPlayers = joined.size
        game.enter = enterCoord
        game.energyMax = TemporossConstants.startingEnergy(joined.size)
        game.energy = game.energyMax
        game.essenceMax = TemporossConstants.startingEssence(joined.size)
        game.essence = game.essenceMax
        game.nextSpecialSpotTick =
            currentTick + TemporossConstants.SPECIAL_FISHING_SPOT_FIRST_DELAY
        games[session.id] = game

        spawnArenaNpcs(game)
        game.fishingSpotMoveTicks +=
            List(game.fishingSpots.size) {
                currentTick +
                    TemporossConstants.FISHING_SPOT_FIRST_MOVE_TICKS +
                    random.of(TemporossConstants.FISHING_SPOT_MOVE_STAGGER + 1)
            }
        environment.start(game)
        game.hosts.getOrNull(0)?.say("Tempoross will surface soon, prepare yourselves!")
        for (player in joined) {
            Cinematic.closeFadeOverlay(player, eventBus)
            player.uuid?.let { game.points[it] = 0 }
            VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, 0)
            player.ifOpenOverlay(
                TemporossConstants.HUD,
                TemporossConstants.HUD_TARGET,
                eventBus,
            )
            playMusic(player, encounterMusic)
        }
        pushHud(session, game)
    }

    private fun spawnArenaNpcs(game: TemporossEncounter) {
        game.boss = spawn(game, BOSS.npc, game.translate(BOSS.source), BOSS.facing)
        for (spawn in FISHING_SPOTS) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
                ?.let { game.fishingSpots += it }
        }
        for (source in SPIRIT_POOLS) {
            spawn(game, TemporossConstants.SPIRIT_POOL_INACTIVE, game.translate(source), Direction.South)
                ?.let { game.spiritPools += it }
        }
        for (spawn in AMMO_CRATES) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
                ?.let { game.crateNpcs += it }
        }
        for (spawn in CANNONEERS) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
                ?.let { game.cannoneers += it }
        }
        for (spawn in HOSTS) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
                ?.let { game.hosts += it }
        }
        for (spawn in AMBIENT) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing, stationary = false)
        }
        for (index in 0 until 4) {
            val cannonCoord = game.translate(TemporossConstants.CANNON_SOURCES[index])
            val cannonType = TemporossConstants.CANNON_LOCS[index].asRSCM(RSCMType.LOC)
            game.cannonLocs[index] = locRepo.findAll(cannonCoord).firstOrNull { it.id == cannonType }
            val crateCoord = game.translate(AMMO_CRATES[index].source)
            val crateType = TemporossConstants.CRATE_EMPTY_LOCS[index].asRSCM(RSCMType.LOC)
            game.crateLocs[index] = locRepo.findAll(crateCoord).firstOrNull { it.id == crateType }
        }
    }

    private fun spawn(
        game: TemporossEncounter,
        symbol: String,
        coord: CoordGrid,
        facing: Direction,
        stationary: Boolean = true,
    ): Npc? {
        val type = ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)) ?: return null
        return runCatching {
                val npc = Npc(type, coord)
                if (stationary) {
                    npc.mode = NpcMode.None
                    npc.moveRestrict = MoveRestrict.NoMove
                }
                npc.respawnDir = facing
                npcRepo.add(npc, Int.MAX_VALUE)
                instanceManager.attachNpc(game.instanceId, npc)
                npc
            }
            .getOrNull()
    }

    private fun driveGames(currentTick: Int) {
        for (session in instanceManager.sessionsForKey(TemporossConstants.INSTANCE_KEY)) {
            val game = games[session.id] ?: continue
            if (session.occupants.isEmpty()) {
                endGame(session, currentTick)
                continue
            }
            if (game.phase != TemporossPhase.WON && game.phase != TemporossPhase.STORM_LOSS) {
                environment.tick(game, occupants(session), currentTick) { player, delta ->
                    awardPoints(player, game, delta)
                }
                tickFishingSpots(game, currentTick)
            }
            when (game.phase) {
                TemporossPhase.INTRO -> {
                    if (currentTick >= game.introEndTick) startEnergyPhase(game, currentTick)
                }
                TemporossPhase.ENERGY,
                TemporossPhase.ENRAGED -> {
                    tickCannons(game, currentTick)
                    tickEnergy(session, game, currentTick)
                }
                TemporossPhase.VULNERABLE -> tickVulnerable(session, game, currentTick)
                TemporossPhase.WON,
                TemporossPhase.STORM_LOSS -> {
                    if (game.phase == TemporossPhase.STORM_LOSS) {
                        tickLoss(session, game, currentTick)
                    }
                    if (currentTick >= game.returnTick) endGame(session, currentTick)
                }
            }
            if (game.phase != TemporossPhase.WON && game.phase != TemporossPhase.STORM_LOSS) {
                pushHud(session, game)
            }
        }
    }

    private fun startEnergyPhase(game: TemporossEncounter, currentTick: Int) {
        game.phase = TemporossPhase.ENERGY
        game.phaseStartTick = currentTick
        game.storm = 0
        game.poolsOpened = false
        transmogBoss(game, TemporossConstants.BOSS_READY)
        setSpiritPools(game, active = false)
        environment.beginEnergy(game, currentTick)
        hideEssenceBar(game)
        showEnergyBar(game)
        game.hosts.getOrNull(0)?.say("Tempoross has surfaced, keep those cannons firing!")
    }

    private fun tickEnergy(
        session: InstanceSession,
        game: TemporossEncounter,
        currentTick: Int,
    ) {
        if (game.energy <= 0) {
            enterVulnerable(session, game, currentTick)
            return
        }
        if (game.phase == TemporossPhase.ENRAGED) {
            game.storm =
                (game.storm + TemporossConstants.ENRAGE_STORM_PER_TICK)
                    .coerceAtMost(TemporossConstants.STORM_MAX)
            if (game.storm >= TemporossConstants.STORM_MAX) {
                loseByStorm(session, game, currentTick)
            }
            return
        }
        game.storm =
            (game.storm + TemporossConstants.STORM_PER_TICK)
                .coerceAtMost(TemporossConstants.STORM_MAX)
        if (game.storm >= TemporossConstants.STORM_MAX) {
            loseByStorm(session, game, currentTick)
            return
        }
    }

    private fun enterVulnerable(
        session: InstanceSession,
        game: TemporossEncounter,
        currentTick: Int,
    ) {
        game.phase = TemporossPhase.VULNERABLE
        game.cycle += 1
        game.energy = 0
        game.storm = 0
        game.shots.clear()
        game.vulnerableStartTick = currentTick
        game.poolsOpened = false
        transmogBoss(game, TemporossConstants.BOSS_WHIRLPOOL)
        game.boss?.anim(TemporossConstants.BOSS_SUBMERGE_ANIM)
        clearSpecialSpot(game)
        game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_SUBMERGE_LINE)
        showEnergyBar(game, 0)
        hideEnergyBar(game)
        showEssenceBar(game)
        broadcast(session, "<col=98ffff>Tempoross is vulnerable!</col>")
    }

    private fun tickVulnerable(
        session: InstanceSession,
        game: TemporossEncounter,
        currentTick: Int,
    ) {
        tickCannons(game, currentTick)
        if (game.essence <= 0) {
            win(session, game, currentTick)
            return
        }
        if (game.energy >= game.energyMax) {
            if (game.cycle >= TemporossConstants.MAX_CYCLES) {
                enrage(session, game, currentTick)
            } else {
                reEmerge(game, currentTick)
            }
            return
        }
        if (currentTick - game.vulnerableStartTick < TemporossConstants.VULNERABLE_START_DELAY) {
            return
        }
        if (!game.poolsOpened) {
            game.poolsOpened = true
            setSpiritPools(game, active = true)
        }
        val regen = TemporossConstants.energyRegenPerTick(game.energyMax)
        game.energy = (game.energy + regen).coerceAtMost(game.energyMax)
    }

    private fun reEmerge(game: TemporossEncounter, currentTick: Int) {
        game.phase = TemporossPhase.ENERGY
        game.phaseStartTick = currentTick
        game.storm = 0
        game.poolsOpened = false
        transmogBoss(game, TemporossConstants.BOSS_READY)
        game.boss?.anim(TemporossConstants.BOSS_REEMERGE_ANIM)
        setSpiritPools(game, active = false)
        environment.beginEnergy(game, currentTick)
        hideEssenceBar(game)
        showEnergyBar(game)
    }

    private fun enrage(
        session: InstanceSession,
        game: TemporossEncounter,
        currentTick: Int,
    ) {
        game.phase = TemporossPhase.ENRAGED
        game.phaseStartTick = currentTick
        game.storm = 0
        setSpiritPools(game, active = false)
        hideEnergyBar(game)
        hideEssenceBar(game)
        broadcast(
            session,
            "<col=ff9e7a>Tempoross has gathered too much energy. The storm is out of control!</col>",
        )
        game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_ENRAGE_LINE)
    }

    private fun loseByStorm(
        session: InstanceSession,
        game: TemporossEncounter,
        currentTick: Int,
    ) {
        val enraged = game.phase == TemporossPhase.ENRAGED
        game.phase = TemporossPhase.STORM_LOSS
        hideEnergyBar(game)
        hideEssenceBar(game)
        game.lossEnraged = enraged
        game.lossStartTick = currentTick
        game.returnTick =
            currentTick +
                if (enraged) {
                    TemporossConstants.ENRAGE_RETREAT_TICKS
                } else {
                    TemporossConstants.LOSS_RETURN_TICKS
                }
        setSpiritPools(game, active = false)
        if (enraged) {
            environment.stop(game, occupants(session))
            game.boss?.anim(TemporossConstants.BOSS_ENRAGE_ANIM)
            for (player in occupants(session)) {
                player.runClientScript(
                    TemporossConstants.WAVE_ADVANCE_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT),
                    TemporossConstants.WAVE_ADVANCE_CLIENT_CYCLES,
                )
            }
            return
        }
        transmogBoss(game, TemporossConstants.BOSS_ENRAGED)
        game.boss?.anim(TemporossConstants.BOSS_ENRAGED_SPAWN_ANIM)
        game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_RETREAT_LINE)
        for (player in occupants(session)) {
            player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
            player.midiSong(TemporossConstants.SAIL_MIDI)
            player.midiJingle(TemporossConstants.LOSE_JINGLE)
            player.runClientScript(
                TemporossConstants.WAVE_ADVANCE_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT),
                TemporossConstants.WAVE_ADVANCE_CLIENT_CYCLES,
            )
            player.mesboxNp(TemporossConstants.LOSS_CANNONS_MESSAGE, eventBus)
            player.uuid?.let { game.points[it] = 0 }
            VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, 0)
        }
        environment.stop(game, occupants(session))
    }

    private fun tickLoss(session: InstanceSession, game: TemporossEncounter, currentTick: Int) {
        if (!game.lossEnraged) return
        val elapsed = currentTick - game.lossStartTick
        val players = occupants(session)
        if (elapsed == TemporossConstants.ENRAGE_HOST_LINE_TICKS) {
            game.hosts.getOrNull(0)?.say("The storm has grown too strong, we must retreat!")
        }
        if (elapsed == TemporossConstants.ENRAGE_TRANSFORM_TICKS) {
            transmogBoss(game, TemporossConstants.BOSS_ENRAGED)
            game.boss?.anim(TemporossConstants.BOSS_ENRAGED_SPAWN_ANIM)
        }
        if (elapsed == TemporossConstants.ENRAGE_RETREAT_TICKS - 2) {
            for (player in players) {
                Cinematic.fadeOverlay(
                    player,
                    startColour = 0,
                    startTransparency = 255,
                    endColour = 0,
                    endTransparency = 0,
                    clientDuration = 50,
                    eventBus = eventBus,
                )
            }
        }
    }

    private fun wearingAngler(player: Player): Boolean {
        val parts = TemporossConstants.OUTFIT_PARTS
        return parts.all { it.trawler in player.worn || it.spirit in player.worn }
    }

    private fun win(session: InstanceSession, game: TemporossEncounter, currentTick: Int) {
        game.phase = TemporossPhase.WON
        game.returnTick = currentTick + TemporossConstants.WIN_RETURN_TICKS
        hideEnergyBar(game)
        hideEssenceBar(game)
        transmogBoss(game, TemporossConstants.BOSS_WHIRLPOOL)
        game.boss?.anim(TemporossConstants.BOSS_DEATH_ANIM)
        setSpiritPools(game, active = false)
        clearSpecialSpot(game)
        transmogVictoryHosts(game)
        game.hosts.getOrNull(0)?.say(TemporossConstants.HOST_VICTORY_LINE)
        globalStats.recordSubdue(currentTick - game.startTick)

        for (player in occupants(session)) {
            player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
            player.midiSong(TemporossConstants.SAIL_MIDI)
            player.midiJingle(TemporossConstants.WIN_JINGLE)
            player.midiSong(TemporossConstants.WIN_MIDI)
            val id = player.uuid ?: continue
            val points = game.pointsFor(id)
            val permits = TemporossConstants.permitsFor(points, random.of(TemporossConstants.PERMIT_STEP_POINTS))
            val totalPermits =
                (player.vars[TemporossConstants.VARBIT_PERMITS] + permits)
                    .coerceAtMost(TemporossConstants.MAX_PERMITS)
            if (permits > 0) {
                VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_PERMITS, totalPermits)
            }
            val kills = player.vars[TemporossConstants.VARP_KILLS] + 1
            VarPlayerIntMapSetter.set(player, TemporossConstants.VARP_KILLS, kills)
            VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, 0)
            game.points[id] = 0

            val stats = game.fightStats.getOrPut(id) { TemporossFightStats() }
            stats.permits = permits
            val completed =
                TemporossCombatAchievements.completed(
                    stats,
                    kills,
                    game.solo || game.startPlayers == 1,
                    wearingAngler(player),
                )
            if (completed.isNotEmpty()) {
                val current = player.vars[TemporossConstants.VARP_CA_TASKS]
                VarPlayerIntMapSetter.set(
                    player,
                    TemporossConstants.VARP_CA_TASKS,
                    current or TemporossCombatAchievements.mask(completed),
                )
            }

            val duration = currentTick - game.startTick
            val previousPoints = player.temporossBestPoints
            val previousTicks = player.temporossBestTicks
            val timeSuffix = TemporossStats.timeSuffix(duration, previousTicks)
            val pointsSuffix = TemporossStats.pointsSuffix(points, previousPoints)

            player.mes("<col=ff9fff>The skies clear as Tempoross retreats to the depths.</col>")
            player.mes("The Spirit Anglers will ferry you back to the Ruins of Unkah in 20 seconds.")
            player.mes("Subdued in <col=ef1020>${formatTime(duration)}</col>$timeSuffix")
            player.mes("Points: <col=ef1020>${formatPoints(points)}</col>$pointsSuffix")
            if (permits > 0) {
                player.mes(
                    "Reward permits: <col=ef1020>$permits</col>. Total permits: <col=ef1020>$totalPermits</col>.",
                )
            }
            player.mes("Your Tempoross kill count is: <col=ff0000>$kills</col>.")

            player.temporossBestPoints = maxOf(previousPoints, points)
            if (duration > 0) {
                player.temporossBestTicks =
                    if (previousTicks > 0) minOf(previousTicks, duration) else duration
            }
        }
        environment.stop(game, occupants(session))
        game.loaders.clear()
        game.poolTicks.clear()
    }

    @OptIn(InternalApi::class)
    private fun endGame(session: InstanceSession, currentTick: Int) {
        val game = games.remove(session.id)
        val players = occupants(session)
        val retreat = game?.lossEnraged == true
        val stormLoss = game?.phase == TemporossPhase.STORM_LOSS
        val won = game?.phase == TemporossPhase.WON
        if (won) {
            for (player in players) {
                player.uuid?.let { recentWins[it] = currentTick + TemporossConstants.RECENT_WIN_TICKS }
            }
        }
        for (player in players) {
            player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
            clearEncounterFish(player)
            if (retreat || stormLoss) {
                player.uuid?.let {
                    val returnTick = currentTick + TemporossConstants.ENRAGE_POINTS_RESET_TICKS
                    pendingPointResets[it] = returnTick
                    pendingReturnDialogues[it] = returnTick
                }
            } else {
                VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, 0)
            }
        }
        game?.let {
            hideEnergyBar(it)
            hideEssenceBar(it)
        }
        for (player in players) {
            val exit = instanceManager.leave(player, session, currentTick)
            player.coords = exit
            player.abortRoute()
            player.clearInteraction()
            if (retreat || stormLoss) {
                Cinematic.closeFadeOverlay(player, eventBus)
                protectedAccess.launchLenient(player) {
                    mesbox(TemporossConstants.ENRAGE_RETREAT_MESSAGE)
                }
                player.midiSong(TemporossConstants.ENRAGE_RETREAT_MIDI, fadeOutSpeed = 50)
            } else {
                if (won) {
                    player.mesboxNp(TemporossConstants.WIN_RETURN_MESSAGE, eventBus)
                }
            }
        }
        game?.let { environment.stop(it, players) }
        game?.let {
            it.points.clear()
            it.loaders.clear()
            it.poolTicks.clear()
            it.shots.clear()
            it.fightStats.clear()
        }
        instanceManager.end(session)
    }

    private fun tickCannons(game: TemporossEncounter, currentTick: Int) {
        val surfaced = isEnergyPhase(game)
        var damaged = false
        for (shot in game.shots.filter { currentTick >= it.impactTick }) {
            game.shots.remove(shot)
            if (surfaced && game.energy > 0) {
                game.energy = (game.energy - shot.ammo.damage).coerceAtLeast(0)
                damaged = true
            }
        }
        if (damaged && game.phase == TemporossPhase.ENERGY) {
            refreshEnergyBar(game)
        }
        for ((index, cannon) in game.cannons.withIndex()) {
            val loc = game.cannonLocs[index] ?: continue
            val disabled = currentTick < cannon.disabledUntil
            if (disabled == cannon.displayedDisabled) continue
            cannon.displayedDisabled = disabled
            val symbol =
                if (disabled) {
                    TemporossConstants.CANNON_DISABLED_LOCS[index]
                } else {
                    TemporossConstants.CANNON_LOCS[index]
                }
            val type = ServerCacheManager.getObject(symbol.asRSCM(RSCMType.LOC)) ?: continue
            locRepo.change(loc, type, Int.MAX_VALUE)
        }
        if (!surfaced || game.energy <= 0) return
        for ((index, cannon) in game.cannons.withIndex()) {
            val loc = game.cannonLocs[index] ?: continue
            if (currentTick < cannon.disabledUntil) continue
            if (currentTick < cannon.nextShot) continue
            val ammo = cannon.ammunition.removeFirstOrNull() ?: continue
            cannon.nextShot = currentTick + TemporossConstants.CANNON_INTERVAL_TICKS
            worldRepo.locAnim(
                loc,
                if (index < 2) {
                    "seq.tempoross_cannon_firing"
                } else {
                    "seq.tempoross_cannon_firing_mirror"
                },
            )
            fireProjectile(game, index, ammo)
            game.shots +=
                TemporossShot(
                    ammo,
                    currentTick + TemporossConstants.PROJECTILE_TICKS,
                    index,
                    loc.coords,
                )
            updateCrateVisual(game, index)
        }
    }

    private fun fireProjectile(game: TemporossEncounter, index: Int, ammo: TemporossAmmo) {
        val boss = game.boss ?: return
        val source = game.translate(TemporossConstants.CANNON_SOURCES[index])
        val target =
            boss.coords.translate(boss.size / 2, boss.size / 2)
        val projectile =
            ProjAnim(
                spotanim = ammo.projectile.asRSCM(RSCMType.SPOTANIM),
                startHeight = TemporossConstants.PROJECTILE_START_HEIGHT,
                endHeight = TemporossConstants.PROJECTILE_END_HEIGHT,
                startTime = 0,
                endTime = TemporossConstants.PROJECTILE_END_CYCLES,
                angle = 0,
                progress = 0,
                sourceIndex = 0,
                targetIndex = boss.slotId + 1,
                startCoord = source,
                endCoord = target,
            )
        worldRepo.projAnim(projectile)
        worldRepo.soundArea(
            source,
            TemporossConstants.CANNON_FIRE_SOUND,
            radius = 5,
        )
        worldRepo.soundArea(
            source,
            TemporossConstants.CANNON_HIT_SOUND,
            delay = 9,
            radius = 5,
        )
        worldRepo.soundArea(
            target,
            TemporossConstants.CANNON_BOSS_HIT_SOUND,
            radius = 11,
        )
        val impact =
            SpotanimType(
                TemporossConstants.HARPOONFISH_PROJECTILE_IMPACT.asRSCM(RSCMType.SPOTANIM),
            )
        worldRepo.spotanimMap(
            impact,
            target,
            height = TemporossConstants.PROJECTILE_IMPACT_HEIGHT,
            delay = TemporossConstants.PROJECTILE_END_CYCLES,
        )
    }

    private fun updateCrateVisual(game: TemporossEncounter, index: Int) {
        val cannon = game.cannons[index]
        val fill =
            when {
                cannon.ammunition.size >= 15 -> 100
                cannon.ammunition.size >= 8 -> 50
                else -> 0
            }
        if (fill == cannon.displayedFill) return
        cannon.displayedFill = fill
        val loc = game.crateLocs[index] ?: return
        val type =
            when (fill) {
                100 -> TemporossConstants.CRATE_FULL_LOCS[index]
                50 -> TemporossConstants.CRATE_HALF_LOCS[index]
                else -> TemporossConstants.CRATE_EMPTY_LOCS[index]
            }
        val objectType = ServerCacheManager.getObject(type.asRSCM(RSCMType.LOC)) ?: return
        locRepo.change(loc, objectType, Int.MAX_VALUE)
    }

    private fun tickFishingSpots(game: TemporossEncounter, currentTick: Int) {
        moveFishingSpots(game, currentTick)
        tickSpecialSpot(game, currentTick)
    }

    private fun moveFishingSpots(game: TemporossEncounter, currentTick: Int) {
        for ((index, spot) in game.fishingSpots.withIndex()) {
            if (currentTick < game.fishingSpotMoveTicks.getOrElse(index) { Int.MAX_VALUE }) {
                continue
            }
            game.fishingSpotMoveTicks[index] =
                currentTick +
                    TemporossConstants.FISHING_SPOT_MOVE_TICKS +
                    random.of(TemporossConstants.FISHING_SPOT_MOVE_STAGGER + 1)
            val tiles = TemporossConstants.FISHING_SPOT_TILES[index]
            val occupied =
                game.fishingSpots
                    .filter { it !== spot }
                    .mapTo(mutableSetOf()) { it.coords }
            game.specialSpot?.let { occupied += it.coords }
            val choices = tiles.map(game::translate).filter { it !in occupied }
            val dest = random.pickOrNull(choices) ?: continue
            spot.telejump(collision, dest)
        }
    }

    private fun tickSpecialSpot(game: TemporossEncounter, currentTick: Int) {
        if (game.specialSpot != null) {
            if (currentTick >= game.specialSpotExpireTick) {
                clearSpecialSpot(game)
            }
            return
        }
        if (currentTick < game.nextSpecialSpotTick) return
        game.nextSpecialSpotTick =
            currentTick + TemporossConstants.SPECIAL_FISHING_SPOT_INTERVAL
        val occupied = game.fishingSpots.mapTo(mutableSetOf()) { it.coords }
        val choices =
            TemporossConstants.SPECIAL_FISHING_TILES
                .map(game::translate)
                .filter { it !in occupied }
        val coord = random.pickOrNull(choices) ?: return
        val spot =
            spawn(game, TemporossConstants.SPECIAL_FISHING_SPOT, coord, Direction.South)
                ?: return
        game.specialSpot = spot
        game.specialSpotExpireTick =
            currentTick + TemporossConstants.SPECIAL_FISHING_SPOT_LIFETIME
        worldRepo.soundArea(coord, TemporossConstants.FISH_SWIM_SOUND, radius = 5)
    }

    private fun clearSpecialSpot(game: TemporossEncounter) {
        game.specialSpot?.let { npcRepo.del(it, Int.MAX_VALUE) }
        game.specialSpot = null
    }

    private fun setSpiritPools(game: TemporossEncounter, active: Boolean) {
        val symbol =
            if (active) {
                TemporossConstants.SPIRIT_POOL_ACTIVE
            } else {
                TemporossConstants.SPIRIT_POOL_INACTIVE
            }
        val type = ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)) ?: return
        for (pool in game.spiritPools) {
            pool.transmog(type, Int.MAX_VALUE)
        }
    }

    private fun transmogBoss(game: TemporossEncounter, symbol: String) {
        val boss = game.boss ?: return
        val type = ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)) ?: return
        if (boss.visType == type) return
        boss.transmog(type, Int.MAX_VALUE)
    }

    private fun transmogVictoryHosts(game: TemporossEncounter) {
        for ((index, host) in game.hosts.withIndex()) {
            val symbol = TemporossConstants.HOST_VICTORY.getOrNull(index) ?: continue
            val type = ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)) ?: continue
            host.transmog(type, Int.MAX_VALUE)
        }
    }

    private fun pushHud(session: InstanceSession, game: TemporossEncounter) {
        if (!game.instantHud) {
            if ((mapClock.cycle - game.startTick) % TemporossConstants.HUD_CADENCE_TICKS != 0) {
                return
            }
        }
        for (player in occupants(session)) {
            val id = player.uuid ?: continue
            val (types, args) = TemporossHud.arguments(game, game.pointsFor(id))
            player.runClientScript(TemporossHud.scriptId, types, args)
        }
        game.instantHud = false
    }

    private fun broadcast(session: InstanceSession, text: String) {
        for (player in occupants(session)) {
            player.mes(text)
        }
    }

    private fun occupants(session: InstanceSession): List<Player> =
        session.occupants.mapNotNull { id -> playerList.firstOrNull { it.uuid == id } }

    private fun clearEncounterFish(player: Player) {
        val fish =
            setOf(
                TemporossConstants.RAW_HARPOONFISH.asRSCM(RSCMType.OBJ),
                TemporossConstants.COOKED_HARPOONFISH.asRSCM(RSCMType.OBJ),
                TemporossConstants.CRYSTAL_HARPOONFISH.asRSCM(RSCMType.OBJ),
            )
        for (slot in player.inv.indices) {
            if (player.inv[slot]?.id in fish) {
                player.inv[slot] = null
            }
        }
    }

    private fun showEnergyBar(game: TemporossEncounter, fill: Int = 100) {
        showBar(game, TemporossConstants.HEADBAR_ENERGY, fill)
    }

    private fun showEssenceBar(game: TemporossEncounter, fill: Int = 100) {
        showBar(game, TemporossConstants.HEADBAR_ESSENCE, fill)
    }

    private fun refreshEnergyBar(game: TemporossEncounter) {
        showEnergyBar(game, percent(game.energy, game.energyMax))
    }

    private fun refreshEssenceBar(game: TemporossEncounter) {
        showEssenceBar(game, percent(game.essence, game.essenceMax))
    }

    private fun showBar(game: TemporossEncounter, headbar: String, fill: Int) {
        val boss = game.boss ?: return
        val id = headbar.asRSCM(RSCMType.HEADBAR)
        val value = fill.coerceIn(0, 100)
        boss.showHeadbar(Headbar.fromNoSource(id, id, value, value, 0, 0))
    }

    private fun hideEnergyBar(game: TemporossEncounter) {
        hideBar(game, TemporossConstants.HEADBAR_ENERGY)
    }

    private fun hideEssenceBar(game: TemporossEncounter) {
        hideBar(game, TemporossConstants.HEADBAR_ESSENCE)
    }

    private fun hideBar(game: TemporossEncounter, headbar: String) {
        game.boss?.removeHeadbar(headbar.asRSCM(RSCMType.HEADBAR))
    }

    private fun percent(value: Int, max: Int): Int {
        if (max <= 0) return 0
        return (value.toLong() * 100 / max).toInt().coerceIn(0, 100)
    }

    private fun formatPoints(points: Int): String = String.format(Locale.ROOT, "%,d", points)

    private fun formatTime(ticks: Int): String {
        val centiseconds = ticks * 60
        val minutes = centiseconds / 6000
        val seconds = (centiseconds % 6000) / 100
        val hundredths = centiseconds % 100
        return if (hundredths == 0) {
            "%d:%02d".format(minutes, seconds)
        } else {
            "%d:%02d.%02d".format(minutes, seconds, hundredths)
        }
    }
}

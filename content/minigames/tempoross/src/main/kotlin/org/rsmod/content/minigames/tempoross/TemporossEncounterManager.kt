package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.stat.baseFishingLvl
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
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
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

@Singleton
class TemporossEncounterManager
@Inject
constructor(
    private val instanceManager: InstanceManager,
    private val npcRepo: NpcRepository,
    private val playerList: PlayerList,
    private val eventBus: EventBus,
    private val random: GameRandom,
    private val mapClock: MapClock,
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

    private val deckPlayers = LinkedHashSet<Long>()

    private val lobbyHud = LinkedHashSet<Long>()

    private var lobbyStartTick = -1

    private var announcedTenSeconds = false

    private val castingOff = mutableListOf<CastOff>()

    private data class CastOff(val players: Set<Player>, val departTick: Int, val solo: Boolean)

    fun tick(currentTick: Int) {
        driveLobbyHud()
        driveLobby(currentTick)
        driveCastOff(currentTick)
        driveGames(currentTick)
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
            player.mes("You need a Fishing level of ${TemporossConstants.REQUIRED_FISHING_LEVEL} to board this boat.")
            return
        }
        if (isOnDeck(player)) {
            player.coords = TemporossConstants.PIER_COORD
            deckPlayers.remove(id)
            if (deckPlayers.isEmpty()) {
                lobbyStartTick = -1
                announcedTenSeconds = false
            }
            return
        }
        player.coords = TemporossConstants.DECK_COORD
        if (deckPlayers.add(id) && lobbyStartTick < 0) {
            lobbyStartTick = currentTick
            announcedTenSeconds = false
        }
    }

    fun startSolo(player: Player, currentTick: Int) {
        if (isCastingOff(player) || instanceManager.sessionForPlayer(player) != null) return
        if (player.baseFishingLvl < TemporossConstants.REQUIRED_FISHING_LEVEL) {
            player.mes("You need a Fishing level of ${TemporossConstants.REQUIRED_FISHING_LEVEL} to board this boat.")
            return
        }
        player.coords = TemporossConstants.DECK_COORD
        player.uuid?.let(deckPlayers::remove)
        beginCastOff(setOf(player), currentTick, solo = true)
    }

    fun gameForPlayer(player: Player): TemporossEncounter? {
        val session = instanceManager.sessionForPlayer(player) ?: return null
        if (session.key != TemporossConstants.INSTANCE_KEY) return null
        return games[session.id]
    }

    fun forfeit(player: Player, currentTick: Int): CoordGrid {
        val session = instanceManager.sessionForPlayer(player)
        if (session == null || session.key != TemporossConstants.INSTANCE_KEY) {
            return TemporossConstants.RETURN_COORD
        }
        player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
        games[session.id]?.points?.remove(player.uuid)
        return instanceManager.leave(player, session, currentTick)
    }

    fun onPlayerLeave(player: Player, instanceId: InstanceId) {
        player.uuid?.let {
            lobbyHud.remove(it)
            deckPlayers.remove(it)
        }
        player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
        games[instanceId]?.points?.remove(player.uuid)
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
                    refreshLobbyHud(player)
                }
            } else if (lobbyHud.remove(id)) {
                player.ifCloseOverlay(TemporossConstants.LOBBY_HUD, eventBus)
            }
        }
    }

    private fun driveLobby(currentTick: Int) {
        if (lobbyStartTick < 0 || deckPlayers.isEmpty()) return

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
            lobbyStartTick = -1
            announcedTenSeconds = false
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
            announcedTenSeconds = false
            return
        }

        if (!announcedTenSeconds && elapsed >= TemporossConstants.LOBBY_DURATION_TICKS - 16) {
            announcedTenSeconds = true
            for (id in deckPlayers) {
                val player = playerList.firstOrNull { it.uuid == id } ?: continue
                player.spam("The mission will begin in the next 10 seconds...")
            }
        }
        for (id in deckPlayers) {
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
                val seconds = remaining * 3 / 5
                val bucket = ((seconds + 4) / 5 * 5).coerceIn(5, 30)
                "$bucket seconds"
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

    private fun beginCastOff(players: Set<Player>, currentTick: Int, solo: Boolean) {
        val departing =
            players
                .filter { playerList.any { online -> online === it } }
                .filter { !isCastingOff(it) && instanceManager.sessionForPlayer(it) == null }
        if (departing.isEmpty()) return
        for (player in departing) {
            player.uuid?.let {
                deckPlayers.remove(it)
                if (lobbyHud.remove(it)) {
                    player.ifCloseOverlay(TemporossConstants.LOBBY_HUD, eventBus)
                }
            }
            player.spam("The Spirit Anglers weigh anchor and sail you out to face Tempoross.")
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
        castingOff += CastOff(departing.toSet(), currentTick + TemporossConstants.DEPART_FADE_TICKS, solo)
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
        game.introEndTick = currentTick + INTRO_TICKS
        game.startPlayers = joined.size
        game.enter = enterCoord
        games[session.id] = game

        spawnArenaNpcs(game)
        for (player in joined) {
            Cinematic.closeFadeOverlay(player, eventBus)
            player.uuid?.let { game.points[it] = 0 }
            player.ifOpenOverlay(
                TemporossConstants.HUD,
                TemporossConstants.HUD_TARGET,
                eventBus,
            )
        }
    }

    private fun spawnArenaNpcs(game: TemporossEncounter) {
        game.boss = spawn(game, BOSS.npc, game.translate(BOSS.source), BOSS.facing)
        for (spawn in FISHING_SPOTS) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
                ?.let { game.fishingSpots += it }
        }
        for (source in SPIRIT_POOLS) {
            spawn(game, SPIRIT_POOL, game.translate(source), Direction.South)
                ?.let { game.spiritPools += it }
        }
        for (spawn in AMMO_CRATES) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
                ?.let { game.crateNpcs += it }
        }
        for (spawn in CANNONEERS) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
        }
        for (spawn in HOSTS) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing)
                ?.let { game.hosts += it }
        }
        for (spawn in AMBIENT) {
            spawn(game, spawn.npc, game.translate(spawn.source), spawn.facing, stationary = false)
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
                endGame(session)
                continue
            }
            if (game.phase == TemporossPhase.INTRO && currentTick >= game.introEndTick) {
                game.phase = TemporossPhase.ENERGY
                transmogBoss(game, "npc.tempoross_boss_ready")
            }
        }
    }

    private fun endGame(session: InstanceSession) {
        val game = games.remove(session.id) ?: return
        for (player in session.occupants.mapNotNull { id -> playerList.firstOrNull { it.uuid == id } }) {
            player.ifCloseOverlay(TemporossConstants.HUD, eventBus)
        }
        game.hosts.clear()
        instanceManager.end(session)
    }

    private fun transmogBoss(game: TemporossEncounter, symbol: String) {
        val boss = game.boss ?: return
        val type = ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)) ?: return
        boss.transmog(type, Int.MAX_VALUE)
    }

    private companion object {
        private const val INTRO_TICKS = 60
        private const val SPIRIT_POOL = "npc.tempoross_p2_fishingspot_inactive"
    }
}

package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.WeakHashMap
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.Constants
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.content.skills.shootingstars.ShootingStarStages
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.Cheat
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.RouteFinding
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

private var Player.randomEventDueMinute by intVarp("varp.random_event_due")

@Singleton
class RandomEvents
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val areas: AreaChecker,
    private val worldRepo: WorldRepository,
    private val collision: CollisionFlagMap,
    private val mapClock: MapClock,
    private val random: GameRandom,
    private val config: ServerConfig,
    private val worldQueues: WorldQueueList,
    private val rooms: EventRooms,
    private val visits: EventVisits,
) : PluginScript() {
    private val registry = LinkedHashMap<String, RandomEvent>()
    private val active = Collections.synchronizedMap(WeakHashMap<Player, Active>())
    private val summons = Collections.synchronizedMap(WeakHashMap<Player, RandomEvent>())
    private lateinit var starLocs: Set<Int>

    fun register(event: RandomEvent) {
        registry[event.key] = event
    }

    fun isActive(player: Player): Boolean = player in active || player in summons

    fun activeNpc(player: Player): Npc? = active[player]?.npc

    override fun ScriptContext.startup() {
        starLocs = ShootingStarStages.ALL.map { it.loc.asRSCM(RSCMType.LOC) }.toSet()
        if (config.gameplay.randomEvents) {
            onPlayerLogin { login(player) }
            onPlayerSoftTimer(SCHEDULE_TIMER) { check(player) }
        }
        onPlayerLogout {
            summons.remove(player)
            active.remove(player)?.let(::leave)
        }
        onPlayerSoftTimer(EVENT_TIMER) { tick(player) }
        onCommand("randomevent") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Spawn a random event beside you (optionally by name)"
            cheat(::summon)
        }
    }

    suspend fun ProtectedAccess.talk(event: RandomEvent, npc: Npc) {
        val entry = active.entries.firstOrNull { it.value.npc === npc }
        if (entry == null || entry.key !== player) {
            val line = entry?.let { event.strangerLine(it.key) } ?: event.partingLine(player)
            if (event.speaksWhenDone) startDialogue(npc) { chatNpc(neutral, line) } else mesbox(line)
            return
        }
        val current = entry.value
        if (current.handedOver || current.ignored || areas.inArea(NO_EVENTS_AREA, player.coords)) {
            val line = event.partingLine(player)
            if (event.speaksWhenDone) startDialogue(npc) { chatNpc(happy, line) } else mesbox(line)
            return
        }
        current.handedOver = true
        with(event) { interact(npc) }
    }

    fun ProtectedAccess.dismiss(npc: Npc) {
        val owner = active.entries.firstOrNull { it.value.npc === npc }?.key
        if (owner !== player) {
            mes("He isn't interested in you.")
            return
        }
        active.remove(player)?.let(::leave)
    }

    fun title(player: Player): String = if (isMale(player)) "Master" else "Mistress"

    fun pronoun(player: Player): String = if (isMale(player)) "he" else "she"

    fun isMale(player: Player): Boolean = player.appearance.bodyType == Constants.bodytype_a

    private fun login(player: Player) {
        val now = nowMinutes()
        var due = if (player.randomEventDueMinute == 0) now + eventDelay() else player.randomEventDueMinute
        while (due <= now) {
            due += offlineExtension()
        }
        player.randomEventDueMinute = due
        player.softTimer(SCHEDULE_TIMER, CHECK_INTERVAL)
    }

    private fun check(player: Player) {
        if (nowMinutes() < player.randomEventDueMinute) {
            player.softTimer(SCHEDULE_TIMER, CHECK_INTERVAL)
            return
        }
        if (player.ui.modals.isNotEmpty() || player.weakQueueList.isNotEmpty) {
            player.softTimer(SCHEDULE_TIMER, 1)
            return
        }
        player.randomEventDueMinute = nowMinutes() + eventDelay()
        player.softTimer(SCHEDULE_TIMER, CHECK_INTERVAL)
        if (player in active || player.transmog != null || !eventsAllowed(player.coords)) return
        if (inRoomOrInstance(player)) return
        val event = random.pickOrNull(registry.values.filter { it.canStart(player) }) ?: return
        spawn(player, event)
    }

    /** A second event would take a tile inside the first room as the tile to return to. */
    private fun inRoomOrInstance(player: Player): Boolean =
        player.coords.x > STATIC_MAP_MAX_X || rooms.room(player) != null || visits.inRoom(player)

    private fun summon(cheat: Cheat) {
        val player = cheat.player
        if (inRoomOrInstance(player)) {
            player.mes("Random events cannot come to you here.")
            return
        }
        if (isActive(player)) {
            player.mes("Your random event is already here.")
            return
        }
        val name = cheat.args.firstOrNull()
        val event =
            if (name == null) {
                random.pickOrNull(registry.values.toList())
            } else {
                registry.values.firstOrNull { it.key.startsWith(name, ignoreCase = true) }
            }
        if (event == null) {
            player.mes("Unknown random event. Available: ${registry.keys.joinToString()}.")
            return
        }
        summons[player] = event
        player.softTimer(EVENT_TIMER, 1)
    }

    private fun spawn(player: Player, event: RandomEvent) {
        val underwater = areas.inArea(UNDERWATER_AREA, player.coords)
        val type = if (underwater) event.underwaterNpc ?: event.npc else event.npc
        val addTile =
            if (event.spawnsBesidePlayer) {
                random.pickOrNull(freeTiles(player.coords, ADJACENT_OFFSETS)) ?: player.coords
            } else {
                player.coords
            }
        val npc = Npc(type, addTile)
        npc.mode = NpcMode.None
        npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        npc.assignSpawnOwner(player, mapClock.cycle)
        val step =
            RouteFinding.naiveDestination(addTile.x, addTile.z, 1, 1, player.coords.x, player.coords.z, 1, 1)
        if (step.x != addTile.x || step.z != addTile.z) {
            npc.walk(CoordGrid(step.x, step.z, addTile.level))
        }
        player.softTimer(EVENT_TIMER, 1)
        active[player] = Active(event, npc, addTile, underwater)
    }

    private fun greet(owner: Player, current: Active) {
        val npc = current.npc
        val tile = current.addTile
        npc.facePlayer(owner)
        npc.anim(current.event.waveAnim)
        npc.say(current.event.greeting(owner))
        if (current.underwater) {
            bubbles(tile)
        } else {
            smokePuff(tile)
            worldRepo.soundArea(tile, current.event.arriveSound, radius = SOUND_RADIUS)
            smokePuff(tile)
            worldRepo.soundArea(tile, PUFF_SOUND, radius = SOUND_RADIUS)
        }
        owner.softTimer(EVENT_TIMER, CALL_INTERVAL - 1)
    }

    private fun tick(owner: Player) {
        summons.remove(owner)?.let {
            spawn(owner, it)
            return
        }
        val current = active[owner]
        if (current == null || !current.npc.isSlotAssigned) {
            active.remove(owner)
            return
        }
        val npc = current.npc
        if (current.handedOver && current.event.staysDuringTalk && isTalking(owner, npc)) {
            owner.softTimer(EVENT_TIMER, 1)
            return
        }
        if (current.handedOver || owner.transmog != null) {
            active.remove(owner)
            leave(current)
            return
        }
        if (current.ignored) {
            active.remove(owner)
            leave(current)
            return
        }
        if (current.calls == 0) {
            current.calls = 1
            greet(owner, current)
            return
        }
        if (current.calls == LIFETIME_TICKS / CALL_INTERVAL) {
            npc.say(current.event.ignoredLine())
            current.ignored = true
            owner.softTimer(EVENT_TIMER, IGNORED_LEAVE_TICKS)
            return
        }
        val besideOwner =
            npc.coords.level == owner.coords.level && npc.coords.chebyshevDistance(owner.coords) <= 1
        if (!besideOwner) {
            npc.teleport(collision, besideTile(owner.coords))
        }
        npc.facePlayer(owner)
        npc.anim(current.event.waveAnim)
        npc.say(random.pick(current.event.callouts(owner)))
        current.calls++
        owner.softTimer(EVENT_TIMER, CALL_INTERVAL)
    }

    private fun isTalking(owner: Player, npc: Npc): Boolean =
        (owner.isDelayed || owner.ui.modals.isNotEmpty()) &&
            npc.coords.level == owner.coords.level &&
            npc.coords.chebyshevDistance(owner.coords) <= TALK_RANGE

    private fun leave(current: Active) {
        val npc = current.npc
        if (!npc.isSlotAssigned) return
        val coords = npc.coords
        npcRepo.del(npc, Int.MAX_VALUE)
        worldQueues.add(1) {
            if (current.underwater) {
                bubbles(coords)
            } else {
                smokePuff(coords)
                worldRepo.soundArea(coords, PUFF_SOUND, radius = SOUND_RADIUS)
            }
        }
    }

    private fun bubbles(coords: CoordGrid) {
        worldRepo.spotanimMap(SpotanimType(BUBBLES.asRSCM(RSCMType.SPOTANIM)), coords, SMOKE_HEIGHT)
        worldRepo.soundArea(coords, UNDERWATER_SOUND, radius = SOUND_RADIUS)
    }

    private fun eventsAllowed(coords: CoordGrid): Boolean {
        if (areas.inArea(NO_EVENTS_AREA, coords)) return false
        val bankAllowed = areas.inArea(BANK_EVENTS_AREA, coords)
        val zone = ZoneKey.from(coords)
        for (x in -1..1) {
            for (z in -1..1) {
                val locs = locRepo.findAll(zone.translate(x, z))
                if (locs.any { blocksEvents(it, coords, bankAllowed) }) return false
            }
        }
        return true
    }

    private fun blocksEvents(loc: LocInfo, coords: CoordGrid, bankAllowed: Boolean): Boolean {
        val content = ServerCacheManager.getObject(loc.id)?.contentGroup
        val range =
            when {
                loc.id in starLocs -> STAR_RANGE
                bankAllowed -> return false
                content == BANK_BOOTH.asRSCM(RSCMType.CONTENT) -> BOOTH_RANGE
                content == BANK_CHEST.asRSCM(RSCMType.CONTENT) -> CHEST_RANGE
                else -> return false
            }
        return loc.coords.level == coords.level && loc.coords.chebyshevDistance(coords) <= range
    }

    private fun smokePuff(coords: CoordGrid) {
        worldRepo.spotanimMap(SpotanimType(SMOKE_PUFF.asRSCM(RSCMType.SPOTANIM)), coords, SMOKE_HEIGHT)
    }

    private fun besideTile(centre: CoordGrid): CoordGrid =
        freeTiles(centre, ADJACENT_OFFSETS).firstOrNull() ?: centre

    private fun freeTiles(centre: CoordGrid, offsets: List<Pair<Int, Int>>): List<CoordGrid> =
        offsets
            .map { (x, z) -> centre.translate(x, z) }
            .filter { collision[it.x, it.z, it.level] and BLOCKED_FLAGS == 0 }

    private fun nowMinutes(): Int = (System.currentTimeMillis() / 60_000).toInt()

    private fun eventDelay(): Int = random.of(MIN_EVENT_DELAY, MAX_EVENT_DELAY)

    private fun offlineExtension(): Int = random.of(MIN_OFFLINE_EXTENSION, MAX_OFFLINE_EXTENSION)

    private class Active(
        val event: RandomEvent,
        val npc: Npc,
        val addTile: CoordGrid,
        val underwater: Boolean,
        var calls: Int = 0,
        var handedOver: Boolean = false,
        var ignored: Boolean = false,
    )

    companion object {
        const val UNDERWATER_AREA = "area.random_event_underwater"
        const val NO_EVENTS_AREA = "area.random_event_none"
        private const val STATIC_MAP_MAX_X = 6399
        const val BANK_EVENTS_AREA = "area.random_event_bank"
        const val BANK_BOOTH = "content.bank_booth"
        const val BANK_CHEST = "content.bank_chest"
        const val SCHEDULE_TIMER = "timer.random_event"
        const val EVENT_TIMER = "timer.random_event_genie"
        const val SMOKE_PUFF = "spotanim.smokepuff"
        const val BUBBLES = "spotanim.100_pirate_underwater_bubbles_spotanim"
        const val UNDERWATER_SOUND = "synth.underwater_macro_bubbles"
        const val PUFF_SOUND = "synth.smokepuff"
        const val FULL_INV_DROP_TICKS = 18_000
        const val LIFETIME_TICKS = 100
        const val CALL_INTERVAL = 10
        private const val SMOKE_HEIGHT = 124
        private const val SOUND_RADIUS = 7
        private const val BOOTH_RANGE = 7
        private const val CHEST_RANGE = 2
        private const val STAR_RANGE = 7
        private const val TALK_RANGE = 5
        private const val IGNORED_LEAVE_TICKS = 3
        private const val CHECK_INTERVAL = 500
        const val MIN_EVENT_DELAY = 60
        const val MAX_EVENT_DELAY = 120
        const val MIN_OFFLINE_EXTENSION = 10
        const val MAX_OFFLINE_EXTENSION = 70
        const val BLOCKED_FLAGS = CollisionFlag.BLOCK_WALK or CollisionFlag.BLOCK_PLAYERS
        val ADJACENT_OFFSETS =
            listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to -1, -1 to 1, 1 to 1)
    }
}

package org.rsmod.content.events.randomevents

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerLogoutRequest
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.map.collision.isZoneValid
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * The private rooms of the random events that fetch the player away. A room is a copy of a map
 * square (or, with a negative square, a real spot in the world) and remembers the tile the player
 * was fetched from. Leaving, running out of time and logging out all end up back on that tile. The
 * login exit coord holds it from the start, so that a save made inside the room recovers there too.
 */
@Singleton
class EventRooms
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val mapClock: MapClock,
    private val eventBus: EventBus,
    private val scenes: EventScenes,
    private val belongings: EventBelongings,
) {
    class Room(
        val kind: String,
        val region: Region?,
        val squareX: Int,
        val squareZ: Int,
        val origin: CoordGrid,
        val deadline: Int,
        val startCycle: Int,
    ) {
        var state: Any? = null
        internal var showing: EventScenes.Showing? = null
        var onExit: ((Player) -> Unit)? = null
        var onTick: ((Player) -> Unit)? = null

        /** Runs once, after the room has ended, with the tile for what the inventory cannot hold. */
        var reward: ((Player, CoordGrid) -> Unit)? = null
        val npcs = ArrayList<Npc>()
    }

    private val rooms = Collections.synchronizedMap(WeakHashMap<Player, Room>())

    fun room(player: Player): Room? = rooms[player]

    fun inRoom(player: Player, kind: String): Boolean = rooms[player]?.kind == kind

    /**
     * Fetches [player] into a copy of map square ([squareX], [squareZ]) at [arrival], or to the
     * real tile [arrival] when [squareX] is negative. Null when every instance slot is taken.
     */
    fun enter(
        player: Player,
        kind: String,
        squareX: Int,
        squareZ: Int,
        arrival: CoordGrid,
        timeLimitTicks: Int,
    ): Room? {
        leave(player)
        val region =
            if (squareX < 0) {
                null
            } else {
                val added = regionRepo.add(square(squareX, squareZ)) ?: return null
                regionRepo.protect(added)
                added
            }
        val room =
            Room(
                kind = kind,
                region = region,
                squareX = squareX,
                squareZ = squareZ,
                origin = player.coords,
                deadline = mapClock.cycle + timeLimitTicks,
                startCycle = mapClock.cycle,
            )
        rooms[player] = room
        player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = room.origin.packed
        PathingEntityCommon.telejump(player, collision, nearestOpen(local(room, arrival)))
        player.softTimer(ROOM_TIMER, CHECK_TICKS)
        room.showing = scenes.enterRoom(player, kind)
        return room
    }

    /**
     * Ends the player's room and puts them back on their origin tile. True only for the call that
     * actually ended it, so whatever reward follows is handed out once.
     */
    fun leave(player: Player): Boolean {
        val room = rooms.remove(player) ?: return false
        close(player, room)
        player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
        PathingEntityCommon.telejump(player, collision, room.origin)
        room.showing?.let { scenes.leave(player, it) }
        room.reward?.invoke(player, room.origin)
        return true
    }

    fun local(room: Room, static: CoordGrid): CoordGrid {
        val region = room.region ?: return static
        return region.normal[static]
    }

    fun static(room: Room, local: CoordGrid): CoordGrid {
        val region = room.region ?: return local
        val dx = local.x - region.southWest.x - REGION_OFFSET
        val dz = local.z - region.southWest.z - REGION_OFFSET
        return CoordGrid(room.squareX * SQUARE + dx, room.squareZ * SQUARE + dz, local.level)
    }

    fun spawn(room: Room, type: String, static: CoordGrid): Npc {
        val npc = Npc(type, nearestOpen(local(room, static)))
        npc.mode = NpcMode.None
        npc.respawns = false
        npcRepo.add(npc, Int.MAX_VALUE)
        room.npcs += npc
        return npc
    }

    fun despawn(room: Room, npc: Npc) {
        room.npcs -= npc
        if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
    }

    fun nearestOpen(coords: CoordGrid): CoordGrid {
        if (isOpen(coords)) return coords
        for (radius in 1..SEARCH_RADIUS) {
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (maxOf(abs(dx), abs(dz)) != radius) continue
                    val next = coords.translate(dx, dz)
                    if (isOpen(next)) return next
                }
            }
        }
        return coords
    }

    internal fun tick(player: Player) {
        val room = rooms[player] ?: return
        if (mapClock.cycle >= room.deadline) {
            player.ifClose(eventBus)
            player.mes("Your time is up.")
            leave(player)
            return
        }
        player.softTimer(ROOM_TIMER, CHECK_TICKS)
        room.onTick?.invoke(player)
    }

    /**
     * The client must be back in the normal map before it logs out: a client that logs out inside
     * an instance shows an empty world on its next login. Leaving the room first and holding the
     * logout until the rebuild has gone out avoids that.
     */
    internal fun logoutRequest(event: SessionStateEvent.LogoutRequest) {
        if (leave(event.player)) {
            event.defer = LOGOUT_DEFER_CYCLES
        }
    }

    /**
     * Logging out ends the event. A telejump here would never run before the save, so the origin
     * goes through the login exit coord, which login applies before the first map build.
     */
    internal fun logout(player: Player) {
        val room = rooms.remove(player) ?: return
        close(player, room)
        room.showing?.let { scenes.end(player, it) }
        player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = room.origin.packed
        room.reward?.invoke(player, room.origin)
    }

    private fun close(player: Player, room: Room) {
        player.clearSoftTimer(ROOM_TIMER)
        room.onExit?.invoke(player)
        belongings.removeEventItems(player)
        for (npc in room.npcs) {
            if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
        }
        room.npcs.clear()
        room.region?.let {
            belongings.clearGround(player, it, room.origin)
            regionRepo.unprotect(it)
        }
    }

    private fun isOpen(coords: CoordGrid): Boolean =
        collision.isZoneValid(coords) &&
            collision[coords.x, coords.z, coords.level] and BLOCKED_FLAGS == 0

    companion object {
        const val ROOM_TIMER = "timer.random_event_room"
        const val SQUARE = 64
        private const val REGION_OFFSET = 32
        private const val SEARCH_RADIUS = 6
        private const val CHECK_TICKS = 5
        const val LOGOUT_DEFER_CYCLES = 3
        private const val BLOCKED_FLAGS = CollisionFlag.BLOCK_WALK or CollisionFlag.BLOCK_PLAYERS

        /** A whole map square, copied into the middle of the instance region. */
        fun square(squareX: Int, squareZ: Int): RegionTemplate =
            RegionTemplate.create {
                copyAllLevels(squareX * 8, squareZ * 8) {
                    regionZoneX = 4
                    regionZoneZ = 4
                    zoneWidth = 8
                    zoneLength = 8
                }
            }
    }
}

@Singleton
class EventRoomsScript @Inject constructor(private val rooms: EventRooms) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogoutRequest { rooms.logoutRequest(this) }
        onPlayerLogout { rooms.logout(player) }
        onPlayerSoftTimer(EventRooms.ROOM_TIMER) { rooms.tick(player) }
    }
}

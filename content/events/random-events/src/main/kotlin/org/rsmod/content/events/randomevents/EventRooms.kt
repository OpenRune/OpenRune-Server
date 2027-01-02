package org.rsmod.content.events.randomevents

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerLogoutRequest
import org.rsmod.api.script.onPlayerSoftTimer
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

private var Player.roomOrigin by intVarp("varp.random_event_room_origin")

/**
 * The private rooms of the random events that fetch the player away. A room is a copy of a map
 * square (or, with a negative square, a real spot in the world) and remembers the tile the player
 * was fetched from. Leaving, running out of time and logging out all end up back on that tile.
 */
@Singleton
class EventRooms
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val mapClock: MapClock,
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
        var onExit: ((Player) -> Unit)? = null
        var onTick: ((Player) -> Unit)? = null
        val npcs = ArrayList<Npc>()
    }

    private val rooms = HashMap<Player, Room>()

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
        rooms.put(player, room)?.let(::release)
        player.roomOrigin = room.origin.packed
        PathingEntityCommon.telejump(player, collision, nearestOpen(local(room, arrival)))
        player.softTimer(ROOM_TIMER, CHECK_TICKS)
        return room
    }

    /**
     * Ends the player's room and puts them back on their origin tile. True only for the call that
     * actually ended it, so whatever reward follows is handed out once.
     */
    fun leave(player: Player): Boolean {
        val room = rooms.remove(player) ?: return false
        room.onExit?.invoke(player)
        release(room)
        player.roomOrigin = 0
        PathingEntityCommon.telejump(player, collision, room.origin)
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
            player.mes("Your time is up.")
            leave(player)
            return
        }
        player.softTimer(ROOM_TIMER, CHECK_TICKS)
        room.onTick?.invoke(player)
    }

    internal fun login(player: Player) {
        if (player in rooms) return
        recoverCrashedRoom(player, player.roomOrigin, collision)
        player.roomOrigin = 0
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
        room.onExit?.invoke(player)
        release(room)
        player.roomOrigin = 0
        player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = room.origin.packed
    }

    private fun release(room: Room) {
        for (npc in room.npcs) {
            if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
        }
        room.npcs.clear()
        room.region?.let(regionRepo::unprotect)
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

        /**
         * A save from inside a room that never logged out cleanly (a crash) still stands in the
         * instance area; [roomVar] still holds the tile the player was fetched from.
         */
        fun recoverCrashedRoom(player: Player, roomVar: Int, collision: CollisionFlagMap) {
            if (roomVar == 0) return
            val inInstance =
                player.coords in RegionRegistry.workingAreaSmall ||
                    player.coords in RegionRegistry.workingAreaLarge
            if (!inInstance) return
            PathingEntityCommon.telejump(player, collision, CoordGrid(roomVar))
        }

        private const val BLOCKED_FLAGS = CollisionFlag.BLOCK_WALK or CollisionFlag.BLOCK_PLAYERS

        /** A whole map square, copied into the middle of the instance region. */
        fun square(squareX: Int, squareZ: Int): RegionTemplate =
            RegionTemplate.create {
                copy(squareX * 8, squareZ * 8, 0) {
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
        onPlayerLogin { rooms.login(player) }
        onPlayerLogoutRequest { rooms.logoutRequest(this) }
        onPlayerLogout { rooms.logout(player) }
        onPlayerSoftTimer(EventRooms.ROOM_TIMER) { rooms.tick(player) }
    }
}

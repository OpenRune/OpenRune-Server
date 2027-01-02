package org.rsmod.content.events.randomevents

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerLogoutRequest
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.map.collision.isZoneValid
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * The private room of a random event: a copy of its map square, with the tile the player came from.
 * Logging out ends the visit and puts the player back on that tile; see [EventRooms] for why the
 * logout waits until they are out of the room.
 */
@Singleton
class EventVisits
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val scenes: EventScenes,
    private val belongings: EventBelongings,
) : PluginScript() {
    class Room(val region: Region, val back: CoordGrid, val event: Int) {
        val npcs = ArrayList<Npc>()
        val taken = HashSet<CoordGrid>()
        var state: Any? = null
        internal var showing: EventScenes.Showing? = null
        var onExit: ((Player) -> Unit)? = null

        /** Runs once, after the room has ended, with the tile for what the inventory cannot hold. */
        var reward: ((Player, CoordGrid) -> Unit)? = null

        fun owns(npc: Npc): Boolean = npc in npcs
    }

    private val rooms = Collections.synchronizedMap(WeakHashMap<Player, Room>())
    private lateinit var tiles: Map<Int, CoordGrid>

    override fun ScriptContext.startup() {
        tiles = requireEnum(TILES_ENUM)
        onPlayerLogoutRequest { if (leaveRoom(player)) defer = EventRooms.LOGOUT_DEFER_CYCLES }
        onPlayerLogout { logout(player) }
    }

    fun roomOf(player: Player): Room? = rooms[player]

    fun inRoom(player: Player): Boolean = player in rooms

    fun enter(player: Player, event: Int): Room? {
        leave(player)
        val origin = tiles.getValue(event * 10 + ORIGIN)
        val arrival = tiles.getValue(event * 10 + ARRIVAL)
        val region = regionRepo.add(template(origin)) ?: return null
        regionRepo.protect(region)
        val room = Room(region, player.coords, event)
        rooms[player] = room
        player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = room.back.packed
        PathingEntityCommon.telejump(player, collision, freeTile(room, arrival))
        room.showing = scenes.enterVisit(player, event)
        return room
    }

    fun leave(player: Player) {
        leaveRoom(player)
    }

    private fun leaveRoom(player: Player): Boolean {
        val room = rooms.remove(player) ?: return false
        close(player, room)
        player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
        PathingEntityCommon.telejump(player, collision, room.back)
        room.showing?.let { scenes.leave(player, it) }
        room.reward?.invoke(player, room.back)
        return true
    }

    private fun logout(player: Player) {
        val room = rooms.remove(player) ?: return
        close(player, room)
        room.showing?.let { scenes.end(player, it) }
        player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = room.back.packed
        room.reward?.invoke(player, room.back)
    }

    fun spawn(room: Room, type: String, role: Int): Npc {
        val tile = freeTile(room, tiles.getValue(room.event * 10 + role))
        val npc = Npc(type, tile)
        npc.mode = NpcMode.None
        npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        room.npcs += npc
        room.taken += tile
        return npc
    }

    fun tile(room: Room, role: Int): CoordGrid =
        room.region.normal[tiles.getValue(room.event * 10 + role)]

    fun despawn(room: Room, npc: Npc) {
        room.npcs -= npc
        room.taken -= npc.spawnCoords
        if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
    }

    private fun close(player: Player, room: Room) {
        room.onExit?.invoke(player)
        belongings.removeEventItems(player)
        room.npcs.filter { it.isSlotAssigned }.forEach { npcRepo.del(it, Int.MAX_VALUE) }
        room.npcs.clear()
        belongings.clearGround(player, room.region, room.back)
        regionRepo.unprotect(room.region)
    }

    private fun template(origin: CoordGrid): RegionTemplate =
        RegionTemplate.create {
            copyAllLevels(origin.x / ZONE_LENGTH, origin.z / ZONE_LENGTH) {
                regionZoneX = 4
                regionZoneZ = 4
                zoneWidth = 8
                zoneLength = 8
            }
        }

    private fun freeTile(room: Room, static: CoordGrid): CoordGrid {
        val centre = room.region.normal[static]
        for (radius in 0..SEARCH_RADIUS) {
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (maxOf(abs(dx), abs(dz)) != radius) continue
                    val tile = centre.translate(dx, dz)
                    if (tile in room.taken) continue
                    if (
                        collision.isZoneValid(tile) &&
                            collision[tile.x, tile.z, tile.level] and RandomEvents.BLOCKED_FLAGS == 0
                    ) {
                        return tile
                    }
                }
            }
        }
        return centre
    }

    companion object {
        const val TILES_ENUM = "enum.random_event_room_tiles"
        const val ORIGIN = 0
        const val ARRIVAL = 1
        const val HOST = 2
        private const val ZONE_LENGTH = 8
        private const val SEARCH_RADIUS = 8
    }
}

abstract class VisitRandomEvent(
    key: String,
    npc: String,
    events: RandomEvents,
    protected val rooms: EventVisits,
) : RandomEvent(key, npc, null, events) {
    override fun canStart(player: Player): Boolean = !rooms.inRoom(player)

    protected fun ProtectedAccess.hostOf(npc: Npc): EventVisits.Room? =
        rooms.roomOf(player)?.takeIf { it.owns(npc) }
}

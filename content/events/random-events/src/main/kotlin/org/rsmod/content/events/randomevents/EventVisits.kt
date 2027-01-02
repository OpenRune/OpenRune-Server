package org.rsmod.content.events.randomevents

import dev.openrune.types.ItemServerType
import dev.openrune.types.NpcMode
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.instances.InstanceAttributes
import kotlin.math.abs
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.script.onPlayerLogin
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

private var Player.roomReturn by intVarp("varp.random_event_return")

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
) : PluginScript() {
    class Room(val region: Region, val back: CoordGrid, val event: Int) {
        val npcs = ArrayList<Npc>()
        val taken = HashSet<CoordGrid>()
        var state: Any? = null
        var onExit: ((Player) -> Unit)? = null

        fun owns(npc: Npc): Boolean = npc in npcs
    }

    private val rooms = HashMap<Player, Room>()
    private val tiles by lazy { enum<Int, CoordGrid>(TILES_ENUM).backing }

    override fun ScriptContext.startup() {
        onPlayerLogin {
            EventRooms.recoverCrashedRoom(player, player.roomReturn, collision)
            player.roomReturn = 0
        }
        onPlayerLogoutRequest { if (leaveRoom(player)) defer = EventRooms.LOGOUT_DEFER_CYCLES }
        onPlayerLogout { logout(player) }
    }

    fun roomOf(player: Player): Room? = rooms[player]

    fun inRoom(player: Player): Boolean = player in rooms || player.roomReturn != 0

    fun enter(player: Player, event: Int): Room? {
        val origin = tiles[event * 10 + ORIGIN] ?: return null
        val arrival = tiles[event * 10 + ARRIVAL] ?: return null
        val region = regionRepo.add(template(origin)) ?: return null
        regionRepo.protect(region)
        val room = Room(region, player.coords, event)
        rooms.put(player, room)?.let(::free)
        player.roomReturn = player.coords.packed
        PathingEntityCommon.telejump(player, collision, freeTile(room, arrival))
        return room
    }

    fun leave(player: Player) {
        leaveRoom(player)
    }

    private fun leaveRoom(player: Player): Boolean {
        val room = rooms.remove(player) ?: return false
        player.roomReturn = 0
        room.onExit?.invoke(player)
        PathingEntityCommon.telejump(player, collision, room.back)
        free(room)
        return true
    }

    private fun logout(player: Player) {
        val room = rooms.remove(player) ?: return
        player.roomReturn = 0
        room.onExit?.invoke(player)
        player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = room.back.packed
        free(room)
    }

    fun spawn(room: Room, type: String, role: Int): Npc? {
        val static = tiles[room.event * 10 + role] ?: return null
        val tile = freeTile(room, static)
        val npc = Npc(type, tile)
        npc.mode = NpcMode.None
        npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        room.npcs += npc
        room.taken += tile
        return npc
    }

    fun tile(room: Room, role: Int): CoordGrid? =
        tiles[room.event * 10 + role]?.let { room.region.normal[it] }

    fun despawn(room: Room, npc: Npc) {
        room.npcs -= npc
        room.taken -= npc.spawnCoords
        if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
    }

    private fun free(room: Room) {
        room.npcs.filter { it.isSlotAssigned }.forEach { npcRepo.del(it, Int.MAX_VALUE) }
        room.npcs.clear()
        regionRepo.unprotect(room.region)
    }

    private fun template(origin: CoordGrid): RegionTemplate =
        RegionTemplate.create {
            copy(origin.x / ZONE_LENGTH, origin.z / ZONE_LENGTH, 0) {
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
        const val TILES_ENUM = "random_event_room_tiles"
        const val ORIGIN = 0
        const val ARRIVAL = 1
        const val HOST = 2
        private const val ZONE_LENGTH = 8
        private const val SEARCH_RADIUS = 8
    }
}

@Singleton
class EventOutfits @Inject constructor(private val rewards: RandomEventRewards) {
    fun pieces(set: Int): List<String> =
        enum<ItemServerType, Int>(PIECES_ENUM)
            .backing
            .mapNotNull { (item, order) ->
                order?.takeIf { it / SET_SIZE == set }?.let { it to rewards.symbol(item) }
            }
            .sortedBy { it.first }
            .map { it.second }

    fun owns(player: Player, obj: String): Boolean =
        player.inv.count(obj) > 0 ||
            player.worn.count(obj) > 0 ||
            (player.invMap[BANK]?.count(obj) ?: 0) > 0

    fun grant(player: Player, set: Int, count: Int): Boolean = grant(player, pieces(set), count)

    fun grant(player: Player, pieces: List<String>, count: Int): Boolean {
        val missing = pieces.filter { !owns(player, it) }
        if (missing.isEmpty()) {
            rewards.give(player, GenieRandomEvent.LAMP)
            return false
        }
        for (piece in missing.take(count)) {
            rewards.give(player, piece)
        }
        return true
    }

    companion object {
        const val PIECES_ENUM = "random_event_outfit_pieces"
        const val CAMO = 2
        const val ZOMBIE = 4
        private const val SET_SIZE = 10
        private const val BANK = "inv.bank"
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

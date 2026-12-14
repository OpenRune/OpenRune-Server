package org.rsmod.content.raids.cox.layout

import kotlin.random.Random
import org.rsmod.api.repo.region.RegionStaticTemplate
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.region.util.RegionRotations
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/** A room as it sits in a raid's copy of the chambers. */
data class CoxMapRoom(
    val index: Int,
    val placed: CoxPlacedRoom,
    val floor: Int,
    val level: Int,
) {
    val type: CoxRoomType
        get() = placed.type

    val rotation: Int
        get() = placed.rotation

    val variant: Int
        get() = placed.variant

    /** Where the room's way in from the floor above, or the raid's spawn, lands (map-local). */
    var bound: CoordGrid? = null
}

/**
 * A raid's private copy of the chambers (tsps `Map.ChambersOfXeric.js`): each room copied from
 * the cache's raid map turned to face the path, floor above floor on levels 3, 2 and 1, the gaps
 * filled with a plain wall zone turned at random, and the Great Olm's chamber beside them on every
 * level. All tiles here are map-local: x and z from the copy's south-west corner.
 *
 * Not on the Wiki: the wall zone, the Olm chamber's source and the bound tiles are tsps' reading
 * of the cache and still need a check in game.
 */
class CoxMap(val layout: CoxLayout, random: Random) {
    val rooms: List<CoxMapRoom>
    val template: RegionStaticTemplate

    val olmEntrance: CoordGrid = olmTile(OLM_ENTRANCE_X, OLM_ENTRANCE_Z, 0)
    val olmCentre: CoordGrid = olmTile(OLM_CENTRE_X, OLM_CENTRE_Z, 0)

    /** Where a player climbing the Olm chamber's rope lands, in the last floor's end room. */
    val olmRopeLanding: CoordGrid?

    init {
        val placedRooms = ArrayList<CoxMapRoom>()
        layout.floors.forEachIndexed { floor, list ->
            val level = CoxLayouts.FLOOR_LEVELS[floor]
            for (room in list) placedRooms += CoxMapRoom(placedRooms.size, room, floor, level)
        }
        rooms = placedRooms
        template = RegionTemplate.create { build(this, random) }
        bindTiles()
        olmRopeLanding = rooms.lastOrNull()?.let { respective(it, BOUND_FLOOR_END) }
    }

    private fun build(template: RegionStaticTemplate, random: Random) {
        val used = HashSet<ZoneKey>()
        for (room in rooms) {
            val placed = room.placed
            for (dx in 0 until CoxLayouts.ROOM_ZONES) {
                for (dz in 0 until CoxLayouts.ROOM_ZONES) {
                    val turned =
                        RegionRotations.translateZone(
                            room.rotation,
                            dx,
                            dz,
                            CoxLayouts.ROOM_ZONES,
                            CoxLayouts.ROOM_ZONES,
                        )
                    val zoneX = placed.gridX * CoxLayouts.ROOM_ZONES + turned.x
                    val zoneZ = placed.gridZ * CoxLayouts.ROOM_ZONES + turned.z
                    val source =
                        ZoneKey(placed.sourceZoneX + dx, placed.sourceZoneZ + dz, placed.type.level)
                    template[zoneX, zoneZ, room.level] = RegionZoneCopy(source, room.rotation, null)
                    used += ZoneKey(zoneX, zoneZ, room.level)
                }
            }
        }
        for (floor in layout.floors.indices) {
            val level = CoxLayouts.FLOOR_LEVELS[floor]
            for (x in 0 until INSTANCE_ZONES) {
                for (z in 0 until OLM_AT_ZONE_Z) {
                    if (ZoneKey(x, z, level) in used) continue
                    template[x, z, level] = RegionZoneCopy(WRAPPER, random.nextInt(4), null)
                }
            }
        }
        for (level in 0..3) {
            for (x in 0 until OLM_WIDTH) {
                for (z in 0 until OLM_LENGTH) {
                    val source = ZoneKey(OLM_ZONE_X + x, OLM_ZONE_Z + z, level)
                    template[OLM_AT_ZONE_X + x, OLM_AT_ZONE_Z + z, level] =
                        RegionZoneCopy(source, 0, null)
                }
            }
        }
    }

    /**
     * A tile of a room's cache copy where it lands in the raid; [width] by [length] is the
     * footprint for an NPC's south-west tile.
     */
    fun roomTile(room: CoxMapRoom, x: Int, z: Int, width: Int = 1, length: Int = width): CoordGrid {
        val localX = x - room.placed.sourceZoneX * 8
        val localZ = z - room.type.zoneZ * 8
        val (tx, tz) = rotateRoomTile(localX, localZ, room.rotation, width, length)
        return CoordGrid(
            room.placed.gridX * ROOM_TILES + tx,
            room.placed.gridZ * ROOM_TILES + tz,
            room.level,
        )
    }

    /** One of three tiles by the version of the room that was copied (left, straight, right). */
    fun respective(room: CoxMapRoom, tiles: List<Pair<Int, Int>?>): CoordGrid? {
        val tile = tiles.getOrNull(room.variant) ?: return null
        return roomTile(room, tile.first, tile.second)
    }

    /** A real-map tile of the Olm's chamber where it is in the copy. */
    fun olmTile(x: Int, z: Int, level: Int): CoordGrid =
        CoordGrid(
            OLM_AT_ZONE_X * 8 + (x - OLM_ZONE_X * 8),
            OLM_AT_ZONE_Z * 8 + (z - OLM_ZONE_Z * 8),
            level,
        )

    fun inOlmChamber(local: CoordGrid): Boolean =
        local.x >= OLM_AT_ZONE_X * 8 &&
            local.x < (OLM_AT_ZONE_X + OLM_WIDTH) * 8 &&
            local.z >= OLM_AT_ZONE_Z * 8 &&
            local.z < (OLM_AT_ZONE_Z + OLM_LENGTH) * 8

    fun roomAt(local: CoordGrid): CoxMapRoom? {
        if (local.x !in 0 until INSTANCE_TILES || local.z !in 0 until INSTANCE_TILES) return null
        if (inOlmChamber(local)) return null
        val gridX = local.x / ROOM_TILES
        val gridZ = local.z / ROOM_TILES
        return rooms.firstOrNull {
            it.level == local.level && it.placed.gridX == gridX && it.placed.gridZ == gridZ
        }
    }

    /** The cache tile a map-local tile of [room] copies (the inverse of [roomTile]). */
    fun staticTile(room: CoxMapRoom, local: CoordGrid): CoordGrid {
        val inX = local.x - room.placed.gridX * ROOM_TILES
        val inZ = local.z - room.placed.gridZ * ROOM_TILES
        val (sx, sz) = rotateRoomTile(inX, inZ, (4 - room.rotation) and 3, 1, 1)
        return CoordGrid(
            room.placed.sourceZoneX * 8 + sx,
            room.type.zoneZ * 8 + sz,
            room.type.level,
        )
    }

    /**
     * The first room's spawn; each floor's start binds the rope's landing in the floor above's
     * end, and each floor's end the hole's landing in the next floor (or the Olm's entrance).
     */
    private fun bindTiles() {
        rooms.forEachIndexed { index, room ->
            room.bound =
                when (room.type) {
                    CoxRoomType.RaidStart -> respective(room, BOUND_RAID_START)
                    CoxRoomType.FloorStartUpstairs ->
                        rooms.getOrNull(index - 1)?.let { respective(it, BOUND_FLOOR_END) }
                    CoxRoomType.FloorEndDownstairs ->
                        rooms.getOrNull(index + 1)?.let { respective(it, BOUND_FLOOR_START) }
                            ?: olmEntrance
                    else -> null
                }
        }
    }

    fun startTile(): CoordGrid = rooms.first().bound ?: CoordGrid(0, 0, CoxLayouts.FLOOR_LEVELS[0])

    companion object {
        const val INSTANCE_ZONES = 16
        const val INSTANCE_TILES = INSTANCE_ZONES * 8
        const val ROOM_TILES = CoxLayouts.ROOM_ZONES * 8
        const val OLM_ZONE_X = 402
        const val OLM_ZONE_Z = 713
        const val OLM_WIDTH = 5
        const val OLM_LENGTH = 7
        const val OLM_AT_ZONE_X = 0
        const val OLM_AT_ZONE_Z = 8
        const val OLM_ENTRANCE_X = 3232
        const val OLM_ENTRANCE_Z = 5719
        const val OLM_CENTRE_X = 3232
        const val OLM_CENTRE_Z = 5734
        private val WRAPPER = ZoneKey(416, 647, 0)

        /** By version (left, straight, right turn): the first room's spawn. */
        val BOUND_RAID_START = listOf(3278 to 5187, 3298 to 5188, 3330 to 5188)

        /** The bottom of the rope up, in a floor's end room. */
        val BOUND_FLOOR_END = listOf(3278 to 5168, 3308 to 5173, null)

        /** The bottom of the hole down, in a floor's start room. */
        val BOUND_FLOOR_START = listOf(3280 to 5711, 3312 to 5711, 3344 to 5711)

        /** A tile of a 32x32 room turned clockwise [rotation] times, as the client turns zones. */
        fun rotateRoomTile(x: Int, z: Int, rotation: Int, width: Int, length: Int): Pair<Int, Int> {
            val last = ROOM_TILES - 1
            val farX = width - 1
            val farZ = length - 1
            return when (rotation and 3) {
                0 -> x to z
                1 -> z to last - x - farX
                2 -> last - x - farX to last - z - farZ
                else -> last - z - farZ to x
            }
        }
    }
}

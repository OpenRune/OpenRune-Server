package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.ServerCacheManager
import dev.openrune.cache.MAPS
import dev.openrune.map.GameMapBuilder
import dev.openrune.map.GameMapDecoder
import dev.openrune.map.loc.MapLocListDecoder
import dev.openrune.map.tile.MapTileDecoder
import dev.openrune.map.util.InlineByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocZoneKey
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.RouteFinding
import org.rsmod.routefinder.collision.CollisionFlagMap

@ResourceLock("ServerCacheManager")
class PlunderRoomMapTest {
    @Test
    fun `every speartrap can be passed and leads to everything in its room`() {
        val cache = ServerCacheManager.init(REVISION)
        try {
            val group = (SQUARE_X shl 8) or SQUARE_Z
            val square = MapSquareKey(SQUARE_X, SQUARE_Z)
            val tiles = MapTileDecoder.decode(InlineByteBuf(cache.data(MAPS, group, 0)!!))
            val spawns = MapLocListDecoder.decode(InlineByteBuf(cache.data(MAPS, group, 1)!!))
            val collision = CollisionFlagMap()
            val southWest = CoordGrid(SQUARE_X * 64, SQUARE_Z * 64)
            for (x in 0 until 64 step 8) for (z in 0 until 64 step 8) {
                collision.allocateIfAbsent(southWest.x + x, southWest.z + z, 0)
            }
            val builder = GameMapBuilder()
            GameMapDecoder.putMaps(collision, square, tiles)
            GameMapDecoder.putLocs(builder, collision, square, tiles, spawns)

            val routes = RouteFinding(collision)
            val locs = builder.locs()
            val rooms = PyramidPlunderRoomRow.all()
            assertEquals(8, rooms.size)
            rooms.forEach { it.assertPassable(routes, locs) }
        } finally {
            cache.close()
        }
    }

    private fun PyramidPlunderRoomRow.assertPassable(
        routes: RouteFinding,
        locs: List<BoundLocInfo>,
    ) {
        val crossing = SpeartrapCrossing(trapSouthWest, trapNorthEast, entry)
        val inRoom = locs.filter {
            it.x in southWest.x..northEast.x && it.z in southWest.z..northEast.z
        }
        val traps = inRoom.filter { it.isType(SPEARTRAP) }
        assertTrue(traps.any { routes.reaches(entry, it) }, "Room $number: no trap in reach")

        val behind = crossing.across(entry)
        assertFalse(routes.reaches(entry, behind), "Room $number: the trap can be walked around")
        assertTrue(routes.reaches(behind, crossing.across(entry)), "Room $number: $behind")
        assertTrue(routes.reaches(entry, crossing.across(behind)), "Room $number: no way back")

        for (lane in listOf(entry, behind).map { crossing.lastLane(crossing.across(it)) }) {
            val spears = crossing.spears(lane)
            assertTrue(traps.any { it.coords == spears }, "Room $number: no spears at $spears")
            val pushedBack = crossing.pushedBack(crossing.pushedBack(lane))
            assertTrue(routes.reaches(crossing.pushedBack(lane), pushedBack), "Room $number")
        }

        val targets = inRoom.filter { loc -> CONTAINERS.any(loc::isType) }
        assertTrue(targets.size >= MIN_TARGETS, "Room $number: only ${targets.size} targets")
        for (target in targets) {
            assertTrue(routes.reaches(behind, target), "Room $number: cannot reach $target")
        }
    }

    private fun RouteFinding.reaches(from: CoordGrid, to: CoordGrid): Boolean =
        findRoute(0, from.x, from.z, to.x, to.z, moveNear = false).success

    private fun RouteFinding.reaches(from: CoordGrid, loc: BoundLocInfo): Boolean =
        findRoute(
                level = 0,
                srcX = from.x,
                srcZ = from.z,
                destX = loc.x,
                destZ = loc.z,
                destWidth = loc.width,
                destLength = loc.length,
                locShape = loc.shapeId,
                locAngle = loc.angleId,
                blockAccessFlags = loc.forceApproachFlags,
                moveNear = false,
            )
            .success

    private fun GameMapBuilder.locs(): List<BoundLocInfo> = buildList {
        for ((packed, zone) in zoneBuilders) {
            val base = ZoneKey(packed).toCoords()
            if (base.level != 0) continue
            for (entry in zone.build().byte2IntEntrySet()) {
                val key = LocZoneKey(entry.byteKey)
                val entity = LocEntity(entry.intValue)
                val type = ServerCacheManager.getObject(entity.id) ?: continue
                add(BoundLocInfo(LocInfo(key.layer, base.translate(key.x, key.z), entity), type))
            }
        }
    }

    private companion object {
        const val REVISION = 243
        const val SQUARE_X = 30
        const val SQUARE_Z = 69
        const val MIN_TARGETS = 18
        const val SPEARTRAP = "loc.ntk_speartrap_inmotion"

        val CONTAINERS =
            listOf(
                "loc.ntk_golden_chest_multi",
                "loc.ntk_sarcophagus_multi",
                "loc.ntk_urn_type1_multi_1",
                "loc.ntk_urn_type1_multi_2",
                "loc.ntk_urn_type1_multi_3",
                "loc.ntk_urn_type1_multi_4",
                "loc.ntk_urn_type1_multi_5",
                "loc.ntk_urn_type2_multi_6",
                "loc.ntk_urn_type2_multi_7",
                "loc.ntk_urn_type2_multi_8",
                "loc.ntk_urn_type2_multi_9",
                "loc.ntk_urn_type2_multi_10",
                "loc.ntk_urn_type3_multi_11",
                "loc.ntk_urn_type3_multi_12",
                "loc.ntk_urn_type3_multi_13",
                "loc.ntk_urn_type3_multi_14",
                "loc.ntk_urn_type3_multi_15",
                "loc.ntk_tomb_door1",
                "loc.ntk_tomb_door2",
                "loc.ntk_tomb_door3",
                "loc.ntk_tomb_door4",
            )
    }
}

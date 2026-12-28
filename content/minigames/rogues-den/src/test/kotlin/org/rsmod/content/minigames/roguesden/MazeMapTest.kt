package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.cache.MAPS
import dev.openrune.map.GameMapBuilder
import dev.openrune.map.GameMapDecoder
import dev.openrune.map.loc.MapLocListDecoder
import dev.openrune.map.tile.MapTileDecoder
import dev.openrune.map.util.InlineByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.table.RoguesdenSectionRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocZoneKey
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.StepValidator
import org.rsmod.routefinder.collision.CollisionFlagMap

/** Walks the real map with everything that the scripts let players do. */
@ResourceLock("ServerCacheManager")
class MazeMapTest {
    @Test
    fun `the maze leads from the entrance to the safes`() = withMaze { maze ->
        val reached = maze.explore(ENTRANCE)

        assertTrue(CoordGrid(3018, 5047, 1) in reached, "The safes are out of reach")
        for (tile in reached.keys) {
            val sections = RoguesdenSectionRow.all().count { it.covers(tile) }
            assertEquals(1, sections, "Sections that cover $tile")
        }
        for ((landing, obstacle) in reached) {
            if (obstacle == null) continue
            assertTrue(maze.isFloor(landing), "$obstacle ends inside a wall at $landing")
            assertTrue(maze.trapsAt(landing).isEmpty(), "$obstacle ends on a trap at $landing")
        }
    }

    @Test
    fun `every gallery door has a passageway up and a ladder back`() = withMaze { maze ->
        val doors = maze.locs.filter { it.isType("loc.roguesden_gallery_door") && it.level == 1 }
        assertEquals(11, doors.size)
        for (door in doors) {
            val passage = door.coords.step(door.angle.opposite)
            val ladder = passage.step(door.angle.opposite).copy(level = 2)
            val upstairs = ladder.step(door.angle.opposite)
            assertTrue(maze.has("loc.roguesden_passage_up", passage), "No passageway at $passage")
            val sunken = maze.has("loc.roguesden_passage_down", ladder.copy(level = 1))
            assertEquals(!sunken, maze.has("loc.roguesden_passage_down", ladder))
            assertEquals(if (sunken) door.angle else null, GalleryScript.SUNKEN_LADDERS[ladder])
            assertTrue(maze.isFloor(upstairs), "No floor at $upstairs")
        }
    }

    private class Maze(val locs: List<BoundLocInfo>, private val collision: CollisionFlagMap) {
        private val steps = StepValidator(collision)
        private val byTile = locs.groupBy { it.coords }

        fun has(type: String, tile: CoordGrid) = byTile[tile].orEmpty().any { it.isType(type) }

        fun isFloor(tile: CoordGrid) = collision[tile.x, tile.z, tile.level] and BLOCKED == 0

        fun trapsAt(tile: CoordGrid): List<MazeTrap> =
            near(tile).flatMap { loc ->
                MazeTrap.entries.filter { loc.isType(it.loc) && it.catches(loc, tile) }
            }

        /** Every tile in reach of [start], with the obstacle that ends there if there is one. */
        fun explore(start: CoordGrid): Map<CoordGrid, String?> {
            val reached = linkedMapOf<CoordGrid, String?>(start to null)
            val open = ArrayDeque(listOf(start))
            while (open.isNotEmpty()) {
                val tile = open.removeFirst()
                for ((next, obstacle) in walk(tile) + cross(tile)) {
                    if (next in reached) continue
                    reached[next] = obstacle
                    open += next
                }
            }
            return reached
        }

        private fun walk(from: CoordGrid): List<Pair<CoordGrid, String?>> = buildList {
            for (dx in -1..1) for (dz in -1..1) {
                if (dx == 0 && dz == 0) continue
                if (!steps.canTravel(from.level, from.x, from.z, dx, dz)) continue
                add(from.translate(dx, dz) to null)
            }
        }

        private fun cross(from: CoordGrid): List<Pair<CoordGrid, String>> =
            near(from).mapNotNull { loc -> loc.leadsTo(from)?.let { it to loc.internalName } }

        private fun BoundLocInfo.leadsTo(from: CoordGrid): CoordGrid? {
            val sweeper = MazeSweeper.entries.firstOrNull { isType(it.loc) }
            val dive = sweeper?.dive(this, from)
            return when {
                dive != null ->
                    if (dive.walksOn) dive.landing.step(dive.direction) else dive.landing
                ONE_WAY.any(::isType) -> coords.step(angle).takeIf { from == coords }
                isType("loc.roguesden_passage_across") ->
                    coords.step(angle.opposite, 3).takeIf { from == coords.step(angle) }
                isType("loc.roguesden_obstacle_contortion_bars") ->
                    coords.step(angle.turn(3)).takeIf { from == coords.step(angle.turn(1)) }
                LEDGES.any(::isType) -> from.directionTo(coords)?.let { direction ->
                    generateSequence(coords) { it.step(direction) }
                        .first { tile -> LEDGES.none { has(it, tile) } }
                }
                else -> null
            }
        }

        private fun near(tile: CoordGrid): List<BoundLocInfo> = buildList {
            for (dx in -3..1) for (dz in -3..1) addAll(byTile[tile.translate(dx, dz)].orEmpty())
        }
    }

    private fun RoguesdenSectionRow.covers(tile: CoordGrid): Boolean =
        areas.chunked(2).any { (southWest, northEast) ->
            tile.x in southWest.x..northEast.x && tile.z in southWest.z..northEast.z
        }

    private fun withMaze(check: (Maze) -> Unit) {
        val cache = ServerCacheManager.init(REVISION)
        try {
            val builder = GameMapBuilder()
            val collision = CollisionFlagMap()
            for (x in SQUARES_X) for (z in SQUARES_Z) {
                val group = (x shl 8) or z
                val tiles = MapTileDecoder.decode(InlineByteBuf(cache.data(MAPS, group, 0)!!))
                val spawns = MapLocListDecoder.decode(InlineByteBuf(cache.data(MAPS, group, 1)!!))
                for (level in 0..3) for (dx in 0 until 64 step 8) for (dz in 0 until 64 step 8) {
                    collision.allocateIfAbsent(x * 64 + dx, z * 64 + dz, level)
                }
                GameMapDecoder.putMaps(collision, MapSquareKey(x, z), tiles)
                GameMapDecoder.putLocs(builder, collision, MapSquareKey(x, z), tiles, spawns)
            }
            check(Maze(builder.locs(), collision))
        } finally {
            cache.close()
        }
    }

    private fun GameMapBuilder.locs(): List<BoundLocInfo> = buildList {
        for ((packed, zone) in zoneBuilders) {
            val base = ZoneKey(packed).toCoords()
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
        const val BLOCKED = 0x200000 or 0x40000 or 0x100
        val SQUARES_X = 46..47
        val SQUARES_Z = 78..79
        val ENTRANCE = CoordGrid(3056, 4992, 1)

        val ONE_WAY =
            listOf(
                "loc.roguesden_obstacle_blocking_door_enter",
                "loc.roguesden_obstacle_door",
                "loc.roguesden_puzzle_door_mosaic",
                "loc.roguesden_puzzle_door_rotation",
            )
        val LEDGES =
            listOf(
                "loc.roguesden_obstacle_wall_hanging_ledge",
                "loc.roguesden_obstacle_floor_balancing_ledge",
            )
    }
}

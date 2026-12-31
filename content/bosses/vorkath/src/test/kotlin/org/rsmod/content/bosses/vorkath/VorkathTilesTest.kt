package org.rsmod.content.bosses.vorkath

import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.map.CoordGrid

class VorkathTilesTest {
    private val random = DefaultGameRandom(Random(1))
    private val open = VorkathTiles { false }

    private fun offset(tile: CoordGrid): Pair<Int, Int> = tile.x - SW.x to tile.z - SW.z

    private fun isBody(tile: CoordGrid): Boolean =
        offset(tile).let { (dx, dz) -> dx in 0..6 && dz in 0..6 }

    @Test
    fun `shots leave from halfway to the player, up to two tiles from the centre`() {
        assertEquals(3 to 1, offset(open.head(SW, SW.translate(2, -3))))
        assertEquals(2 to 1, offset(open.head(SW, SW.translate(1, -5))))
        assertEquals(1 to 4, offset(open.head(SW, SW.translate(-5, 6))))
        assertEquals(1 to 2, offset(open.head(SW, SW.translate(-3, 1))))
        assertEquals(4 to 1, offset(open.head(SW, SW.translate(6, -2))))
    }

    @Test
    fun `acid covers every cell, both spans of each wall and the player, never the body`() {
        repeat(200) {
            val pools = open.acidPools(SW, PLAYER, random)
            assertTrue(PLAYER in pools)
            assertTrue(pools.none(::isBody))
            assertEquals(pools.size, pools.distinct().size)
            assertTrue(pools.size in 56..57)
            val offsets = pools.map(::offset)
            for (edge in listOf(VorkathTiles.ARENA_MIN, VorkathTiles.ARENA_MAX)) {
                assertEquals(2, offsets.count { (dx, _) -> dx == edge })
                assertEquals(2, offsets.count { (_, dz) -> dz == edge })
            }
        }
    }

    @Test
    fun `acid skips blocked tiles`() {
        val wall = VorkathTiles { it.x < SW.x }
        assertTrue(wall.acidPools(SW, PLAYER, random).all { it.x >= SW.x })
    }

    @Test
    fun `the spawn lands eight tiles away with a walk that misses the body`() {
        repeat(200) {
            val landing = checkNotNull(open.spawnLanding(SW, PLAYER, random))
            assertEquals(8, landing.chebyshevDistance(PLAYER))
            assertTrue(!isBody(landing))
        }
    }

    @Test
    fun `the spawn lands closer when nothing further has a clear walk`() {
        val pit = VorkathTiles { it.chebyshevDistance(PLAYER) > 3 }
        assertEquals(3, pit.spawnLanding(SW, PLAYER, random)?.chebyshevDistance(PLAYER))
        assertNull(VorkathTiles { true }.spawnLanding(SW, PLAYER, random))
    }

    @Test
    fun `loot falls on the open tile beside the body nearest the player`() {
        assertEquals(3 to -1, offset(open.loot(SW, SW.translate(3, -6))))
        val blockedSouth = VorkathTiles { it.z < SW.z }
        assertEquals(-1 to 3, offset(blockedSouth.loot(SW, SW.translate(-4, -1))))
    }

    private companion object {
        val SW = CoordGrid(2269, 4062)
        val PLAYER = CoordGrid(2272, 4057)
    }
}

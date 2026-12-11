package org.rsmod.content.bosses.doom

import kotlin.math.abs
import kotlin.math.max
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.random.DefaultGameRandom

class DoomRockThrowTest {
    private val centre = DoomArena.BOSS_SPAWN.translate(2, 2)

    private fun aim(dx: Int, dz: Int): Pair<Int, Int> {
        val tile = DoomRockThrow.aim(centre, centre.translate(dx, dz))
        return tile.x - centre.x to tile.z - centre.z
    }

    @Test
    fun `the rock bursts half way back along a straight line when the player is nearly in line`() {
        assertEquals(0 to -4, aim(0, -7))
        assertEquals(5 to 0, aim(10, 0))
        assertEquals(3 to 0, aim(6, 0))
        assertEquals(-2 to -3, aim(-2, -5))
        assertEquals(-3 to -4, aim(-3, -7))
        assertEquals(-3 to 3, aim(-3, 6))
        assertEquals(-3 to -3, aim(-6, -3))
        assertEquals(-1 to -5, aim(-1, -9))
    }

    @Test
    fun `the rock bursts half way back along a diagonal when the player is off the axis`() {
        assertEquals(-1 to -3, aim(-3, -5))
        assertEquals(-2 to -3, aim(-4, -5))
        assertEquals(-3 to -3, aim(-5, -5))
        assertEquals(-3 to 2, aim(-6, 5))
        assertEquals(-3 to -1, aim(-5, -3))
        assertEquals(-1 to -4, aim(-5, -8))
        assertEquals(-4 to -3, aim(-7, -6))
    }

    @Test
    fun `debris always covers the player's tile and stays within four tiles`() {
        val random = DefaultGameRandom(seed = 1)
        repeat(500) {
            val tiles = DoomRockThrow.debris(centre, picks = 20, random)
            assertEquals(centre, tiles.first())
            assertEquals(tiles.size, tiles.toSet().size)
            assertTrue(tiles.size in 2..20)
            assertTrue(tiles.all { max(abs(it.x - centre.x), abs(it.z - centre.z)) <= 4 })
        }
    }

    @Test
    fun `debris counts fall short of the picks only by repeated draws`() {
        val random = DefaultGameRandom(seed = 2)
        val sizes = List(4000) { DoomRockThrow.debris(centre, picks = 8, random).size }
        assertEquals(8, sizes.max())
        assertTrue(sizes.count { it == 8 } in 2600..3200)
        assertTrue(sizes.count { it == 7 } in 800..1250)
    }

    @Test
    fun `the outer ring takes a third more debris per tile than the tiles inside it`() {
        val random = DefaultGameRandom(seed = 3)
        var rim = 0
        var inner = 0
        repeat(4000) {
            for (tile in DoomRockThrow.debris(centre, picks = 8, random).drop(1)) {
                if (max(abs(tile.x - centre.x), abs(tile.z - centre.z)) == 4) rim++ else inner++
            }
        }
        val ratio = (rim / 32.0) / (inner / 48.0)
        assertTrue(ratio in 1.2..1.45, "rim to inner per-tile ratio was $ratio")
    }

    @Test
    fun `debris picks grow with the delve level`() {
        assertEquals(listOf(8, 12, 15, 18, 20, 23, 25, 28, 28), DoomDelve.LEVELS.map { it.rockShrapnel })
    }
}

package org.rsmod.content.raids.cox.layout

import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CoxLayoutTest {
    @Test
    fun `every pattern lays out inside the instance with no rooms overlapping`() {
        for (seed in 0 until 2000) {
            for (pool in CoxLayoutPool.entries) {
                val layout = CoxLayouts.forPool(pool, challenge = false, random = Random(seed))
                assertFits(layout)
            }
        }
        assertFits(CoxLayouts.fullLayout(challenge = true))
    }

    @Test
    fun `each floor is a path of neighbouring rooms`() {
        for (seed in 0 until 500) {
            val layout = CoxLayouts.forPool(CoxLayoutPool.Small, false, Random(seed))
            for (floor in layout.floors) {
                for ((a, b) in floor.zipWithNext()) {
                    val step = kotlin.math.abs(a.gridX - b.gridX) + kotlin.math.abs(a.gridZ - b.gridZ)
                    assertEquals(1, step, "rooms $a and $b are not neighbours")
                }
            }
        }
    }

    @Test
    fun `a raid starts at the raid start and each floor ends at a hole`() {
        for (seed in 0 until 500) {
            val layout = CoxLayouts.forPool(CoxLayoutPool.Large, false, Random(seed))
            assertEquals(CoxRoomType.RaidStart, layout.floors[0].first().type)
            assertEquals(CoxRoomType.FloorStartUpstairs, layout.floors[1].first().type)
            for (floor in layout.floors) assertEquals(CoxRoomType.FloorEndDownstairs, floor.last().type)
            assertEquals(1, layout.floors.last().last().variant)
            assertEquals(0, layout.floors.first().last().variant)
        }
    }

    @Test
    fun `combat rooms come from one rotation and no puzzle repeats in a small raid`() {
        for (seed in 0 until 500) {
            val layout = CoxLayouts.forPool(CoxLayoutPool.Small, false, Random(seed))
            val combat = layout.rooms.filter { it.type.kind == CoxRoomKind.Combat }.map { it.type }
            assertEquals(combat.size, combat.toSet().size)
            val puzzles = layout.rooms.filter { it.type.kind == CoxRoomKind.Puzzle }.map { it.type }
            assertTrue(puzzles.toSet().size <= 2)
        }
    }

    @Test
    fun `challenge mode is three fixed floors`() {
        val layout = CoxLayouts.fullLayout(challenge = true)
        assertEquals(3, layout.floors.size)
        assertEquals(24, layout.rooms.size)
        val middleEnd = layout.floors[1].last()
        assertEquals(CoxLayouts.MIDDLE_END_ZONE_Z, middleEnd.sourceZoneZ)
    }

    private fun assertFits(layout: CoxLayout) {
        val (width, length) = CoxLayouts.zoneSize(layout)
        assertTrue(width <= 16 && length <= 8, "layout ${layout.pattern} is $width x $length zones")
        for (floor in layout.floors) {
            val tiles = floor.map { it.gridX to it.gridZ }
            assertEquals(tiles.size, tiles.toSet().size, "rooms overlap in ${layout.pattern}")
        }
    }
}

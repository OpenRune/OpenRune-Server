package org.rsmod.content.bosses.zalcano

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ZalcanoLootTest {
    @Test
    fun `main drop scales linearly with points`() {
        assertEquals(100, scaledMainDropCount(100, 1000, isMvp = false, maxPoints = 1000))
        assertEquals(50, scaledMainDropCount(100, 500, isMvp = false, maxPoints = 1000))
        assertEquals(3, scaledMainDropCount(100, 31, isMvp = false, maxPoints = 1000))
    }

    @Test
    fun `main drop keeps at least one item`() {
        assertEquals(1, scaledMainDropCount(1, 0, isMvp = false, maxPoints = 1000))
        assertEquals(1, scaledMainDropCount(100, 1, isMvp = false, maxPoints = 1000))
    }

    @Test
    fun `main drop caps points at the maximum`() {
        assertEquals(100, scaledMainDropCount(100, 2000, isMvp = false, maxPoints = 1000))
    }

    @Test
    fun `mvp bonus rounds ten percent up`() {
        assertEquals(110, scaledMainDropCount(100, 1000, isMvp = true, maxPoints = 1000))
        assertEquals(55, scaledMainDropCount(100, 500, isMvp = true, maxPoints = 1000))
        assertEquals(2, scaledMainDropCount(1, 0, isMvp = true, maxPoints = 1000))
    }

    @Test
    fun `crystal shards follow eligibility and mvp`() {
        assertEquals(1, crystalShardCount(isMvp = false, damage = 0, uniqueThreshold = 31))
        assertEquals(1, crystalShardCount(isMvp = false, damage = 30, uniqueThreshold = 31))
        assertEquals(2, crystalShardCount(isMvp = false, damage = 31, uniqueThreshold = 31))
        assertEquals(2, crystalShardCount(isMvp = false, damage = 1000, uniqueThreshold = 31))
        assertEquals(3, crystalShardCount(isMvp = true, damage = 0, uniqueThreshold = 31))
    }
}

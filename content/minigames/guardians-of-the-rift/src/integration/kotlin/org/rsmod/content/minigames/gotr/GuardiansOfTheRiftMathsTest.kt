package org.rsmod.content.minigames.gotr

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GuardiansOfTheRiftMathsTest {
    @Test
    fun `the formulas give the recorded and documented values`() {
        assertEquals(listOf(250, 5_000, 5_200, 21_000), listOf(1, 20, 21, 100).map(RiftGame::requiredPower))
        assertEquals(listOf(1, 5, 2), listOf(1 to 70, 6 to 20, 3 to 50).map { (dmg, def) -> RiftBattle.barrierDamage(dmg, def) })
        assertEquals(listOf(8, 13, 13), listOf(1, 136, 300).map { RiftBattle.leechCount(13, it) })
        assertEquals(listOf(1, 1, 4, 5, 5), listOf(1, 19, 49, 52, 99).map(RiftMining::essenceXp))

        val yields = (0..<RiftMining.YIELD_ROLL).groupingBy { RiftMining.extraResources(67, it) }.eachCount()
        assertEquals(mapOf(2 to 210, 1 to 240, 0 to 550), yields)
        assertEquals(1, RiftMining.extraResources(level = 1, roll = 0))

        assertEquals(500, RiftRewards.scaledCount(500, level = 77, required = 77))
        assertEquals(158, RiftRewards.scaledCount(500, level = 15, required = 20))
        assertEquals(50, RiftRewards.scaledCount(500, level = 10, required = 20))
        assertEquals(12, RiftRewards.scaledCount(120, level = 27, required = 77))
        assertEquals(1, RiftRewards.scaledCount(5, level = 1, required = 77))
    }
}

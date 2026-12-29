package org.rsmod.api.player.stat

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player

@ResourceLock("ServerCacheManager")
class StatOperationsTest {
    @Test
    fun `statSub uses base stat level for percent drain`() {
        val player = player(base = 99, current = 10)

        player.statSub(HITPOINTS, constant = 0, percent = 10)
        assertEquals(1, player.hitpoints)
    }

    @Test
    fun `statSub cumulatively decreases over multiple calls`() {
        val player = player(base = 99, current = 10)

        player.statSub(HITPOINTS, constant = 3, percent = 0)
        assertEquals(7, player.hitpoints)

        player.statSub(HITPOINTS, constant = 2, percent = 0)
        assertEquals(5, player.hitpoints)

        player.statSub(HITPOINTS, constant = 1, percent = 0)
        assertEquals(4, player.hitpoints)
    }

    @Test
    fun `statSub caps at 0`() {
        val player = player(base = 99, current = 99)

        player.statSub(HITPOINTS, constant = 0, percent = 100)
        assertEquals(0, player.hitpoints)

        player.statSub(HITPOINTS, constant = 100, percent = 0)
        assertEquals(0, player.hitpoints)

        player.statSub(HITPOINTS, constant = 0, percent = 100)
        assertEquals(0, player.hitpoints)

        player.statSub(HITPOINTS, constant = 100, percent = 100)
        assertEquals(0, player.hitpoints)
    }

    @Test
    fun `statAdd uses base stat level for percent boost`() {
        val player = player(base = 99, current = 1)

        player.statAdd(HITPOINTS, constant = 0, percent = 100)
        assertEquals(100, player.hitpoints)
    }

    @Test
    fun `statAdd accumulates over multiple calls`() {
        val player = player(base = 99, current = 1)

        player.statAdd(HITPOINTS, constant = 5, percent = 0)
        assertEquals(6, player.hitpoints)

        player.statAdd(HITPOINTS, constant = 10, percent = 0)
        assertEquals(16, player.hitpoints)
    }

    @Test
    fun `statAdd caps at 255`() {
        val player = player(base = 99, current = 200)

        player.statAdd(HITPOINTS, constant = 0, percent = 100)
        assertEquals(255, player.hitpoints)

        player.statAdd(HITPOINTS, constant = 100, percent = 0)
        assertEquals(255, player.hitpoints)

        player.statAdd(HITPOINTS, constant = 0, percent = 100)
        assertEquals(255, player.hitpoints)

        player.statAdd(HITPOINTS, constant = 100, percent = 100)
        assertEquals(255, player.hitpoints)
    }

    @Test
    fun `statBoost caps correctly based on constant and percent`() {
        val player = player(base = 99, current = 99)

        player.statBoost(HITPOINTS, constant = 5, percent = 10)
        assertEquals(113, player.hitpoints)

        player.statBoost(HITPOINTS, constant = 5, percent = 10)
        assertEquals(113, player.hitpoints)
    }

    @Test
    fun `statBoost ignores subsequent lower-level boosts`() {
        val player = player(base = 99, current = 99)

        player.statBoost(HITPOINTS, constant = 6, percent = 0)
        assertEquals(105, player.hitpoints)

        player.statBoost(HITPOINTS, constant = 3, percent = 0)
        assertEquals(105, player.hitpoints)
    }

    @Test
    fun `statBoost maintains highest threshold from multiple calls`() {
        val player = player(base = 99, current = 99)

        player.statBoost(HITPOINTS, constant = 3, percent = 0)
        assertEquals(102, player.hitpoints)

        player.statBoost(HITPOINTS, constant = 6, percent = 0)
        assertEquals(105, player.hitpoints)
    }

    @Test
    fun `statDrain ignores subsequent lower-level drains`() {
        val player = player(base = 80, current = 80)

        player.statDrain(HITPOINTS, constant = 40, percent = 0)
        assertEquals(40, player.hitpoints)

        player.statDrain(HITPOINTS, constant = 30, percent = 0)
        assertEquals(40, player.hitpoints)
    }

    @Test
    fun `statDrain maintains lowest threshold from multiple calls`() {
        val player = player(base = 80, current = 80)

        player.statDrain(HITPOINTS, constant = 30, percent = 0)
        assertEquals(50, player.hitpoints)

        player.statDrain(HITPOINTS, constant = 40, percent = 0)
        assertEquals(40, player.hitpoints)
    }

    @Test
    fun `statHeal caps below-base healing at base`() {
        val player = player(base = 99, current = 1)

        player.statHeal(HITPOINTS, constant = 0, percent = 100)
        assertEquals(99, player.hitpoints)
    }

    @Test
    fun `statHeal preserves boosted hitpoints`() {
        val player = player(base = 50, current = 55)

        player.statHeal(HITPOINTS, constant = 0, percent = 100)
        assertEquals(55, player.hitpoints)
    }

    private fun player(base: Int, current: Int) = Player().apply {
        statMap.setBaseLevel(HITPOINTS, base.toByte())
        statMap.setCurrentLevel(HITPOINTS, current.toByte())
    }

    companion object {
        private const val HITPOINTS = "stat.hitpoints"

        @BeforeAll
        @JvmStatic
        fun loadCache() {
            ServerCacheManager.init(240).close()
        }
    }
}

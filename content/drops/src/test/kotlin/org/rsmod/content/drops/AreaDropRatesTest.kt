package org.rsmod.content.drops

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AreaDropRatesTest {
    @Test
    fun `Larran's key rate follows the published curve`() {
        fun rate(level: Int, slayerMonster: Boolean = false, slayerCave: Boolean = false) =
            WildernessSlayerDrops.keyRate(level, slayerMonster, slayerCave)

        assertEquals(listOf(1972, 100, 99, 96, 50, 50), listOf(1, 80, 81, 92, 350, 700).map { rate(it) })
        assertEquals(41, rate(350, slayerMonster = true))
        assertEquals(43, rate(350, slayerCave = true))
        assertEquals(35, rate(350, slayerMonster = true, slayerCave = true))
    }

    @Test
    fun `hitpoints decide shard, totem and enchantment rates`() {
        assertEquals(listOf(310, 66, 66), listOf(35, 400, 450).map(CatacombsDrops::shardRate))
        assertEquals(listOf(465, 100), listOf(35, 400).map(CatacombsDrops::totemRate))
        assertEquals(listOf(292, 80, 80), listOf(35, 300, 900).map(WildernessSlayerDrops::enchantmentRate))
    }
}

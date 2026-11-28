package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.types.dbcol.DbHelper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.QuestRow
import org.rsmod.api.table.TemporossCasketRewardsRow
import org.rsmod.api.table.TemporossFishBandsRow
import org.rsmod.api.table.TemporossRewardMainRow
import org.rsmod.api.table.TemporossRewardUniquesRow

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TemporossRewardsTest {
    @Test
    fun `reward tables match the wiki weights`() {
        assertEquals(201, TemporossRewardUniquesRow.all().sumOf { it.weight })
        assertEquals(160, TemporossRewardMainRow.all().sumOf { it.weight })
        assertEquals(230, TemporossCasketRewardsRow.all().sumOf { it.weight })

        val bands = TemporossFishBandsRow.all().groupBy { it.level }
        assertEquals(listOf(35, 40, 46, 50, 76, 79, 81), bands.keys.sorted())
        for ((level, rows) in bands) {
            assertEquals(5, rows.size, "fish slots at level $level")
            assertEquals(80, rows.sumOf { it.weight }, "fish weights at level $level")
        }
    }

    @Test
    fun `reward table metadata is valid`() {
        for (row in TemporossRewardUniquesRow.all()) {
            assertTrue(row.weight > 0)
            assertTrue(row.minimum in 1..row.maximum)
        }
        for (row in TemporossRewardMainRow.all()) {
            assertTrue(row.weight > 0)
            if (!row.fish) {
                assertTrue(row.minimum in 1..row.maximum)
            }
        }
        for (row in TemporossCasketRewardsRow.all()) {
            assertTrue(row.weight > 0)
            assertTrue(row.minimum in 1..row.maximum)
        }
    }

    @Test
    fun `custom rows do not spill into the quest table`() {
        val questRows = DbHelper.table("dbtable.quest")
        assertEquals(listOf(0), questRows.map { it.tableId }.distinct())
        for (row in questRows) {
            QuestRow(row).sortname
        }
        assertEquals(
            setOf(64500),
            TemporossRewardUniquesRow.all().map { it.tableId }.toSet(),
        )
        assertEquals(
            setOf(64501),
            TemporossRewardMainRow.all().map { it.tableId }.toSet(),
        )
        assertEquals(
            setOf(64502),
            TemporossFishBandsRow.all().map { it.tableId }.toSet(),
        )
        assertEquals(
            setOf(64503),
            TemporossCasketRewardsRow.all().map { it.tableId }.toSet(),
        )
    }

    @Test
    fun `stat formatting matches the captured messages`() {
        assertEquals("1:48", TemporossStats.time(180))
        assertEquals("1:48.60", TemporossStats.time(181))
        assertEquals("-", TemporossStats.time(0))
        assertEquals("8,000", TemporossStats.points(8_000))
    }

    @Test
    fun `personal best suffixes match the captured messages`() {
        assertEquals(" (new personal best).", TemporossStats.timeSuffix(180, 0))
        assertEquals(" (new personal best).", TemporossStats.timeSuffix(179, 180))
        assertEquals(". Personal best: 1:48.", TemporossStats.timeSuffix(181, 180))
        assertEquals(" (new personal best).", TemporossStats.pointsSuffix(5_000, 0))
        assertEquals(" (new personal best).", TemporossStats.pointsSuffix(5_001, 5_000))
        assertEquals(". Personal best: 5,000.", TemporossStats.pointsSuffix(4_999, 5_000))
        assertEquals(".", TemporossStats.pointsSuffix(0, 0))
    }

    @Test
    fun `unique rolls follow the captured wiki order`() {
        assertEquals("obj.temporosspet", rollUnique(0).obj)
        assertEquals("obj.dragon_harpoon", rollUnique(1).obj)
        assertEquals("obj.poh_trophydrop_harpoonfish", rollUnique(2).obj)
        assertEquals("obj.tome_of_water_uncharged", rollUnique(7).obj)
        assertEquals("obj.fish_barrel_closed", rollUnique(12).obj)
        assertEquals("obj.tackle_box", rollUnique(32).obj)
        assertEquals("obj.soaked_page", rollUnique(52, uniqueAmount = 5).obj)
    }

    @Test
    fun `unique is added alongside the main reward`() {
        val random =
            FixedRandom(
                exclusive = mutableListOf(52, 90, 0),
                ranges = mutableListOf(5, 40),
            )
        val rewards = TemporossRewards.roll(81, random) { false }
        assertEquals(2, rewards.size)
        assertEquals("obj.spirit_flakes", rewards[0].obj)
        assertEquals("obj.soaked_page", rewards[1].obj)
        assertTrue(rewards[1].unique)
    }

    @Test
    fun `duplicate unique becomes twenty five soaked pages`() {
        val barrel = rollUnique(12, uniqueAmount = 40) { it == "obj.fish_barrel_closed" }
        assertEquals("obj.soaked_page", barrel.obj)
        assertEquals(25, barrel.count)

        val tackle = rollUnique(32, uniqueAmount = 40) { it == "obj.tackle_box" }
        assertEquals("obj.soaked_page", tackle.obj)
        assertEquals(25, tackle.count)
    }

    @Test
    fun `main table falls through after the unique range`() {
        val flakes = rollMain(90, 40)
        assertEquals("obj.spirit_flakes", flakes.obj)
        assertEquals(40, flakes.count)
        assertFalse(flakes.noted)

        val fish = rollMain(0, 35)
        assertEquals("obj.raw_bass", fish.obj)
        assertEquals(35, fish.count)
        assertTrue(fish.noted)
    }

    @Test
    fun `fish bands use the player's base level`() {
        val herring = rollMain(0, 35, level = 35)
        assertEquals("obj.raw_herring", herring.obj)

        val bass = rollMain(0, 35, level = 81)
        assertEquals("obj.raw_bass", bass.obj)
    }

    @Test
    fun `casket roll uses the noted first row`() {
        val random = FixedRandom(exclusive = mutableListOf(0), ranges = mutableListOf(1))
        val reward = TemporossRewards.rollCasket(random)
        assertEquals("obj.rune_med_helm", reward.obj)
        assertTrue(reward.noted)
    }

    private fun rollUnique(
        uniqueRoll: Int,
        uniqueAmount: Int = 1,
        mainAmount: Int = 40,
        owns: (String) -> Boolean = { false },
    ): TemporossRewards.Reward {
        val random =
            FixedRandom(
                exclusive = mutableListOf(uniqueRoll, 90, 0),
                ranges = mutableListOf(uniqueAmount, mainAmount),
            )
        return TemporossRewards.roll(81, random, owns).last()
    }

    private fun rollMain(
        mainRoll: Int,
        amount: Int,
        fishRoll: Int = 0,
        level: Int = 81,
    ): TemporossRewards.Reward {
        val random =
            FixedRandom(
                exclusive = mutableListOf(201, mainRoll, fishRoll),
                ranges = mutableListOf(amount),
            )
        return TemporossRewards.roll(level, random) { false }.first()
    }

    private class FixedRandom(
        private val exclusive: MutableList<Int>,
        private val ranges: MutableList<Int>,
    ) : GameRandom {
        override fun of(maxExclusive: Int): Int {
            val value = exclusive.removeFirst()
            require(value in 0 until maxExclusive) { "$value !in 0..<$maxExclusive" }
            return value
        }

        override fun of(minInclusive: Int, maxInclusive: Int): Int {
            val value = ranges.removeFirst()
            require(value in minInclusive..maxInclusive) {
                "$value !in $minInclusive..$maxInclusive"
            }
            return value
        }

        override fun randomDouble(): Double = 0.0
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}

package org.rsmod.content.raids.cox.reward

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.random.GameRandom

class CoxLootRollerTest {
    private class Scripted(private val doubles: List<Double>, private val ints: List<Int>) :
        GameRandom {
        private val doubleQueue = ArrayDeque(doubles)
        private val intQueue = ArrayDeque(ints)

        override fun of(maxExclusive: Int): Int = error("Unused")

        override fun of(minInclusive: Int, maxInclusive: Int): Int {
            val next = intQueue.removeFirstOrNull() ?: maxInclusive
            return next.coerceIn(minInclusive, maxInclusive)
        }

        override fun randomDouble(): Double = doubleQueue.removeFirstOrNull() ?: NEVER

        companion object {
            const val NEVER = 0.999999
        }
    }

    @Test
    fun `each 8676 points is one percent of a unique`() {
        val roller = CoxLootRoller<String>(Scripted(listOf(0.0099), emptyList()))
        assertEquals(1, roller.uniqueRolls(8676))
        val miss = CoxLootRoller<String>(Scripted(listOf(0.0101), emptyList()))
        assertEquals(0, miss.uniqueRolls(8676))
    }

    @Test
    fun `points past the cap roll again`() {
        val roller = CoxLootRoller<String>(Scripted(listOf(0.0, 0.0, 0.0), emptyList()))
        assertEquals(2, roller.uniqueRolls(CoxLootRoller.UNIQUE_CAP + 1))
        val capped = CoxLootRoller<String>(Scripted(listOf(0.656, 0.99), emptyList()))
        assertEquals(1, capped.uniqueRolls(CoxLootRoller.UNIQUE_CAP + 10))
    }

    @Test
    fun `no points means no unique`() {
        assertEquals(0, CoxLootRoller<String>(Scripted(listOf(0.0), emptyList())).uniqueRolls(0))
    }

    @Test
    fun `common amounts scale with personal points and give at least one`() {
        val coal = CoxCommon("obj.cert_coal", 6553)
        assertEquals(6553, CoxLootRoller.common(coal, 131_071).count)
        assertEquals(6553, CoxLootRoller.common(coal, 500_000).count)
        assertEquals(3276, CoxLootRoller.common(coal, 65_535).count)
        assertEquals(1, CoxLootRoller.common(coal, 0).count)
        assertEquals(1, CoxLootRoller.common(CoxCommon("obj.raids_ancient_relic", 1), 131_071).count)
    }

    @Test
    fun `the two common lines are always different`() {
        for (first in 0 until CoxLootRoller.COMMONS.size) {
            for (second in 0 until CoxLootRoller.COMMONS.size - 1) {
                val roller = CoxLootRoller<String>(Scripted(emptyList(), listOf(first, second)))
                val (a, b) = roller.commons(10_000)
                assertNotEquals(a.obj, b.obj)
            }
        }
    }

    @Test
    fun `a unique replaces the commons and goes to a raider by points`() {
        // One unique roll hits; receiver roll lands in "b"'s share; unique pick; olmlet misses.
        val random = Scripted(listOf(0.0), listOf(150, 0, 2))
        val roll =
            CoxLootRoller<String>(random)
                .roll(
                    entrants = listOf("a", "b"),
                    present = setOf("a", "b"),
                    pointsOf = { if (it == "a") 100 else 200 },
                    totalPoints = 300,
                    challenge = false,
                    inTime = false,
                    ownsTablet = { true },
                )
        assertEquals(listOf("b" to "obj.raids_prayerscroll"), roll.uniques)
        assertEquals(listOf(CoxLootItem("obj.raids_prayerscroll", 1)), roll.loot["b"])
        assertEquals(2, roll.loot.getValue("a").size)
    }

    @Test
    fun `a unique for someone who left is lost`() {
        val random = Scripted(listOf(0.0), listOf(0, 0))
        val roll =
            CoxLootRoller<String>(random)
                .roll(
                    entrants = listOf("gone", "here"),
                    present = setOf("here"),
                    pointsOf = { if (it == "gone") 1000 else 1 },
                    totalPoints = 1001,
                    challenge = false,
                    inTime = false,
                    ownsTablet = { true },
                )
        assertTrue(roll.uniques.isEmpty())
        assertEquals(2, roll.loot.getValue("here").size)
        assertTrue("gone" !in roll.loot)
    }

    @Test
    fun `unique weights match the wiki`() {
        assertEquals(60, CoxLootRoller.UNIQUES.sumOf { it.normal })
        assertEquals(56, CoxLootRoller.UNIQUES.sumOf { it.challenge })
    }
}

package org.rsmod.content.raids.toa.raid.loot

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.random.GameRandom
import org.rsmod.content.raids.toa.raid.ToaPoints
import org.rsmod.game.entity.Player

class ToaLootRollerTest {
    @Test
    fun `unique level is piecewise by raid level`() {
        assertEquals(300.0, ToaLootMath.uniqueLevel(300))
        assertEquals(340.0, ToaLootMath.uniqueLevel(400))
        assertEquals(360.0, ToaLootMath.uniqueLevel(490))
    }

    @Test
    fun `raid unique chance is one percent per divisor and caps at 55 percent`() {
        assertEquals(0.01, ToaLootMath.uniqueChance(3_700.0, 400), 1e-9)
        assertEquals(0.1, ToaLootMath.uniqueChance(37_000.0, 400), 1e-9)
        assertEquals(0.55, ToaLootMath.uniqueChance(512_000.0, 400), 1e-9)
        val points = (1..8).associate { "$it" to 50_000 }
        val roll = roller(doubles = listOf(0.55)).rollRaid(points, 400) { true }
        assertNull(roll.unique)
        assertEquals(points.keys, roll.commons.keys)
    }

    @Test
    fun `fang and lightbearer weights change every five raid levels`() {
        val levels = listOf(0, 300, 305, 350, 375, 400, 425, 450, 460, 500, 600)
        assertEquals(
            listOf(70, 70, 69, 60, 50, 40, 40, 40, 38, 30, 30),
            levels.map(ToaLootMath::fangWeight),
        )
        assertEquals(
            listOf(70, 70, 69, 60, 55, 50, 45, 40, 39, 35, 35),
            levels.map(ToaLootMath::lightbearerWeight),
        )
    }

    @Test
    fun `common quantity scales by points and raid level boost`() {
        assertEquals(10_000, ToaLootMath.commonQuantity(10_000, 1, 150))
        assertEquals(13_500, ToaLootMath.commonQuantity(10_000, 1, 400))
        assertEquals(1, ToaLootMath.commonQuantity(10_000, 0, 500))
        assertEquals(1, ToaLootMath.commonQuantity(10, 7_500, 150))
    }

    @Test
    fun `entry mode gives three quarters of the rounded quantity`() {
        assertEquals(91, ToaLootMath.commonQuantity(12_289, 100, 0))
        assertEquals(8, ToaLootMath.commonQuantity(12_289, 1_100, 0))
        assertEquals(2, ToaLootMath.commonQuantity(12_289, 3_200, 145))
        assertEquals(122, ToaLootMath.commonQuantity(12_289, 100, 150))
    }

    @Test
    fun `thread chance scales to triple at fifteen kills and drops once owned`() {
        assertEquals(0.1, ToaLootMath.threadChance(0, false), 1e-9)
        assertEquals(0.3, ToaLootMath.threadChance(15, false), 1e-9)
        assertEquals(0.3, ToaLootMath.threadChance(400, false), 1e-9)
        assertEquals(0.02, ToaLootMath.threadChance(15, true), 1e-9)
    }

    @Test
    fun `jewel chance is four fiftieths scaling to triple at seventy five kills`() {
        assertEquals(0.08, ToaLootMath.jewelChance(0, false), 1e-9)
        assertEquals(0.24, ToaLootMath.jewelChance(75, false), 1e-9)
        assertEquals(0.08, ToaLootMath.jewelChance(75, true), 1e-9)
    }

    @Test
    fun `elite clue chance caps and applies the combat achievement bonus after`() {
        assertEquals(0.05, ToaLootMath.eliteClueChance(10_000, false), 1e-9)
        assertEquals(0.25, ToaLootMath.eliteClueChance(1_000_000, false), 1e-9)
        assertEquals(0.2625, ToaLootMath.eliteClueChance(1_000_000, true), 1e-9)
    }

    @Test
    fun `pet chance uses the scaled level`() {
        assertEquals(0.01 * 35_000 / (350_000 - 700 * 400.0), ToaLootMath.petChance(35_000, 400), 1e-9)
        assertEquals(
            ToaLootMath.petChance(35_000, 550),
            ToaLootMath.petChance(35_000, 600),
            1e-9,
        )
    }

    @Test
    fun `group points pass a roll neither player could pass alone`() {
        val points = linkedMapOf("a" to 10_000, "b" to 30_000)
        val beforeBoundary = roller(doubles = listOf(0.1, 0.249)).rollRaid(points, 400) { true }
        assertEquals("a", beforeBoundary.unique?.winner)
        val atBoundary = roller(doubles = listOf(0.1, 0.25)).rollRaid(points, 400) { true }
        assertEquals("b", atBoundary.unique?.winner)
    }

    @Test
    fun `a raid awards at most one unique`() {
        val points = linkedMapOf("a" to 20_000, "b" to 20_000)
        val roll = roller(doubles = listOf(0.0, 0.0)).rollRaid(points, 400) { true }
        assertEquals("a", roll.unique?.winner)
        assertEquals("fang", roll.unique?.obj)
        assertEquals(setOf("b"), roll.commons.keys)
    }

    @Test
    fun `configured boost raises the group win threshold`() {
        val points = mapOf("a" to 20_000)
        val boosted = roller(doubles = listOf(0.1), boost = 4.0)
        assertEquals("a", boosted.rollRaid(points, 400) { true }.unique?.winner)
        val plain = roller(doubles = listOf(0.1))
        assertNull(plain.rollRaid(points, 400) { true }.unique)
    }

    @Test
    fun `departed players contribute to chance but cannot receive loot`() {
        val current = Player()
        val departed = Player()
        val scores = ToaPoints(listOf(current, departed))
        scores.setLoot(current, 20_000)
        scores.setLoot(departed, 30_000)
        scores.remove(departed, 1.0)
        scores.completeRoom(1, 5_000, false)
        val roll =
            roller(doubles = listOf(0.1))
                .rollRaid(mapOf("a" to scores.lootPoints(current)), 400, scores.departedUniquePoints) { true }

        assertEquals("a", roll.unique?.winner)
        assertEquals(0, scores.lootPoints(departed))
        assertEquals(30_000.0, scores.departedUniquePoints)
    }

    @Test
    fun `out of level unique is kept only on the one in fifty roll`() {
        val points = mapOf("a" to 20_000)
        val kept = roller(doubles = listOf(0.0), ints = listOf(0)).rollRaid(points, 500) { false }
        assertFalse(requireNotNull(kept.unique).consolation)
        assertTrue(kept.commons.isEmpty())
        val lost = roller(doubles = listOf(0.0), ints = listOf(1)).rollRaid(points, 500) { false }
        assertTrue(requireNotNull(lost.unique).consolation)
        assertEquals(setOf("a"), lost.commons.keys)
    }

    @Test
    fun `unique winner gets no commons and low points get dung instead`() {
        val points = linkedMapOf("winner" to 20_000, "dung" to 1_000, "common" to 20_000)
        val roll = roller(doubles = listOf(0.0, 0.0)).rollRaid(points, 150) { true }
        assertEquals("winner", roll.unique?.winner)
        assertEquals(setOf("dung"), roll.dung)
        assertEquals(setOf("common"), roll.commons.keys)
        assertEquals(ToaLootMath.COMMON_ROLLS, roll.commons.getValue("common").size)
    }

    @Test
    fun `forcing a unique does not make a dung chest eligible`() {
        val roll = roller().rollRaid(mapOf("a" to 1_499), 400, 50_000.0, forceUnique = true) { true }
        assertNull(roll.unique)
        assertEquals(setOf("a"), roll.dung)
    }

    private fun roller(
        doubles: List<Double> = emptyList(),
        ints: List<Int> = emptyList(),
        boost: Double = 1.0,
    ) =
        ToaLootRoller<String>(
            ScriptedRandom(doubles, ints),
            pickCommon = { CommonDrop("coins", 1) },
            pickUnique = { _, _ -> "fang" },
            rateBoost = { boost },
        )

    private class ScriptedRandom(doubles: List<Double>, ints: List<Int>) : GameRandom {
        private val doubles = doubles.iterator()
        private val ints = ints.iterator()

        override fun of(maxExclusive: Int): Int = ints.next()

        override fun of(minInclusive: Int, maxInclusive: Int): Int = ints.next()

        override fun randomDouble(): Double = doubles.next()
    }
}

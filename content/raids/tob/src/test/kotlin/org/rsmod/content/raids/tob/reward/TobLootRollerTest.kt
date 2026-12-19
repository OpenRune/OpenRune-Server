package org.rsmod.content.raids.tob.reward

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.random.GameRandom

class TobLootRollerTest {
    private class Doubles(vararg rolls: Double) : GameRandom {
        private val queue = ArrayDeque(rolls.toList())

        override fun of(maxExclusive: Int): Int = error("Unused")

        override fun of(minInclusive: Int, maxInclusive: Int): Int = error("Unused")

        override fun randomDouble(): Double = queue.removeFirstOrNull() ?: NEVER
    }

    private fun roller(random: GameRandom) =
        TobLootRoller<String>(
            random,
            pickCommon = { TobLootItem("obj.cert_coal", 500) },
            pickUnique = { "obj.scythe_of_vitur_uncharged" },
        )

    @Test
    fun `a death costs a fifth of a raider's standing and never goes below nothing`() {
        assertEquals(1.0, TobLootMath.standing(0), 1e-9)
        assertEquals(0.6, TobLootMath.standing(2), 1e-9)
        assertEquals(0.0, TobLootMath.standing(7), 1e-9)
    }

    @Test
    fun `team standing averages everyone`() {
        val raiders = listOf(TobRaider("a", 0, 1), TobRaider("b", 5, 1))
        assertEquals(0.5, TobLootMath.teamStanding(raiders), 1e-9)
    }

    @Test
    fun `common counts scale down but never below one`() {
        assertEquals(500, TobLootMath.commonCount(500, 1.0))
        assertEquals(100, TobLootMath.commonCount(500, 0.2))
        assertEquals(1, TobLootMath.commonCount(3, 0.1))
    }

    @Test
    fun `no unique gives three merged common rolls to everyone who dealt damage`() {
        val raiders = listOf(TobRaider("a", 0, 100), TobRaider("b", 0, 50))
        val roll = roller(Doubles(NEVER)).roll(raiders, TobLootRates.NORMAL)
        assertNull(roll.winner)
        assertEquals(listOf(TobLootItem("obj.cert_coal", 1500)), roll.loot["a"])
        assertEquals(listOf(TobLootItem("obj.cert_coal", 1500)), roll.loot["b"])
    }

    @Test
    fun `the unique replaces the winner's commons only`() {
        val raiders = listOf(TobRaider("a", 0, 100), TobRaider("b", 0, 100))
        val roll = roller(Doubles(0.0, 0.0)).roll(raiders, TobLootRates.NORMAL)
        assertEquals("a", roll.winner)
        assertEquals(listOf(TobLootItem("obj.scythe_of_vitur_uncharged", 1)), roll.loot["a"])
        assertEquals(listOf(TobLootItem("obj.cert_coal", 1500)), roll.loot["b"])
    }

    @Test
    fun `the unique goes by damage share`() {
        val raiders = listOf(TobRaider("a", 0, 100), TobRaider("b", 0, 300))
        val roll = roller(Doubles(0.0, 0.5)).roll(raiders, TobLootRates.NORMAL)
        assertEquals("b", roll.winner)
    }

    @Test
    fun `a raider who dealt no damage can never win the unique`() {
        val raiders = listOf(TobRaider("idle", 0, 0), TobRaider("a", 0, 100))
        val roll = roller(Doubles(0.0, 0.0)).roll(raiders, TobLootRates.NORMAL)
        assertEquals("a", roll.winner)
        assertEquals(
            listOf(TobLootItem(TobLootRoller.CABBAGE, 1), TobLootItem(TobLootRoller.MESSAGE, 1)),
            roll.loot["idle"],
        )
    }

    @Test
    fun `no unique is rolled when nobody dealt damage`() {
        val raiders = listOf(TobRaider("a", 0, 0), TobRaider("b", 0, 0))
        val roll = roller(Doubles(0.0, 0.0)).roll(raiders, TobLootRates.NORMAL)
        assertNull(roll.winner)
        assertNull(roll.unique)
    }

    @Test
    fun `a raider who dealt no damage gets the cabbage and the message`() {
        val raiders = listOf(TobRaider("a", 0, 0))
        val roll = roller(Doubles(NEVER)).roll(raiders, TobLootRates.NORMAL)
        assertEquals(
            listOf(TobLootItem(TobLootRoller.CABBAGE, 1), TobLootItem(TobLootRoller.MESSAGE, 1)),
            roll.loot["a"],
        )
    }

    @Test
    fun `entry mode never rolls a unique and cuts commons by four fifths`() {
        val raiders = listOf(TobRaider("a", 0, 100))
        val roll = roller(Doubles(0.0, 0.0, NEVER)).roll(raiders, TobLootRates.ENTRY)
        assertNull(roll.winner)
        assertTrue(roll.loot.getValue("a").any { it.obj == TobLootRoller.ELITE_CLUE })
        assertEquals(300, roll.loot.getValue("a").first { it.obj == "obj.cert_coal" }.count)
    }

    @Test
    fun `a wiped out team can't roll a unique`() {
        val raiders = listOf(TobRaider("a", 5, 100))
        val roll = roller(Doubles(0.0)).roll(raiders, TobLootRates.NORMAL)
        assertNull(roll.winner)
    }

    private companion object {
        const val NEVER = 0.999_999
    }
}

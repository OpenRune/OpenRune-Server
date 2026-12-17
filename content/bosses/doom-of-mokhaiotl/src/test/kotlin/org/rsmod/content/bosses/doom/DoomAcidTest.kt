package org.rsmod.content.bosses.doom

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.random.DefaultGameRandom

class DoomAcidTest {
    @Test
    fun `bleeds per hitsplat follow the delve level`() {
        assertNull(DoomDelve.of(1).acid)
        assertNull(DoomDelve.of(2).acid)
        assertEquals(2, DoomDelve.of(3).acid?.maxBleeds)
        for (level in 4..7) assertEquals(3, DoomDelve.of(level).acid?.maxBleeds)
        for (level in 8..9) assertEquals(4, DoomDelve.of(level).acid?.maxBleeds)
    }

    @Test
    fun `the first bleed is the tile outside the middle of the boss's edge`() {
        val random = DefaultGameRandom(seed = 1)
        repeat(200) { assertEquals(3 to 0, AcidSpread(maxBleeds = 4).bleeds(random).first()) }
    }

    @Test
    fun `each later bleed is within two of the tile one further out, never that tile`() {
        val random = DefaultGameRandom(seed = 2)
        val steps = mutableSetOf<Pair<Int, Int>>()
        repeat(5000) {
            val bleeds = AcidSpread(maxBleeds = 4).bleeds(random).map { it!! }
            assertEquals(4, bleeds.size)
            for ((from, to) in bleeds.zipWithNext()) steps += (to.first - from.first) to (to.second - from.second)
        }
        val expected = (-1..3).flatMap { along -> (-2..2).map { along to it } }.toSet() - (1 to 0)
        assertEquals(expected, steps)
    }

    @Test
    fun `the second bleed of a delve three hit covers the five by five beyond the edge but not its middle`() {
        val random = DefaultGameRandom(seed = 3)
        val seen = mutableSetOf<Pair<Int, Int>>()
        repeat(3000) { seen += AcidSpread(maxBleeds = 2).bleeds(random)[1]!! }
        val expected = (2..6).flatMap { along -> (-2..2).map { along to it } }.toSet() - (4 to 0)
        assertEquals(expected, seen)
    }

    @Test
    fun `later bleeds only land on free tiles and the chain goes on from the last one placed`() {
        val random = DefaultGameRandom(seed = 4)
        repeat(1000) {
            val bleeds = AcidSpread(maxBleeds = 4).bleeds(random) { along, _ -> along <= 3 }
            for (bleed in bleeds.drop(1)) assertTrue(bleed!!.first <= 3)
            for ((from, to) in bleeds.map { it!! }.zipWithNext()) {
                assertTrue((to.first - from.first to to.second - from.second) in DoomAcid.STEPS)
            }
        }
    }

    @Test
    fun `a bleed with no free tile is dropped`() {
        val bleeds = AcidSpread(maxBleeds = 3).bleeds(DefaultGameRandom(seed = 5)) { _, _ -> false }
        assertEquals(listOf(3 to 0, null, null), bleeds)
        assertFalse(DoomAcid.STEPS.contains(1 to 0))
        assertEquals(24, DoomAcid.STEPS.size)
    }
}

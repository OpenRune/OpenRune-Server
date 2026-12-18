package org.rsmod.content.other.special.attacks.ranged

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.api.random.GameRandom

class DarkBowSpecialAttackTest {
    @ParameterizedTest
    @CsvSource("false, false, 5", "true, false, 8", "false, true, 7", "true, true, 10")
    fun `each missed arrow deals the special attack minimum`(
        dragonArrows: Boolean,
        imbued: Boolean,
        minimum: Int,
    ) {
        val hits = rollDescentHits(DefaultGameRandom(0L), 50, dragonArrows, imbued) { false }

        assertEquals(minimum, hits.first)
        assertEquals(minimum, hits.second)
    }

    @Test
    fun `only the accurate arrow can roll above the minimum and dragon damage is capped`() {
        val random = object : GameRandom by DefaultGameRandom(0L) {
            override fun of(minInclusive: Int, maxInclusive: Int): Int = maxInclusive
        }
        val accuracy = listOf(false, true).iterator()
        val hits = rollDescentHits(random, 60, dragonArrows = true, imbued = false) { accuracy.next() }

        assertEquals(8, hits.first)
        assertEquals(48, hits.second)
    }

    @Test
    fun `accurate imbued hits roll up from the special attack minimum`() {
        val random = object : GameRandom by DefaultGameRandom(0L) {
            override fun of(minInclusive: Int, maxInclusive: Int): Int = minInclusive + 1
        }
        val hits = rollDescentHits(random, 40, dragonArrows = false, imbued = true) { true }

        assertEquals(8, hits.first)
        assertEquals(8, hits.second)
    }

    @Test
    fun `imbued hits retain their minimum when the maximum hit is lower`() {
        val hits = rollDescentHits(DefaultGameRandom(0L), 6, dragonArrows = true, imbued = true) { true }

        assertEquals(10, hits.first)
        assertEquals(10, hits.second)
    }
}

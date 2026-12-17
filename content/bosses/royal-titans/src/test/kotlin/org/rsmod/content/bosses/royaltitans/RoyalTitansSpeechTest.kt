package org.rsmod.content.bosses.royaltitans

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.rsmod.api.random.GameRandom

class RoyalTitansSpeechTest {
    private val iceWord = Regex("\\bice\\b", RegexOption.IGNORE_CASE)
    private val fireWord = Regex("\\b(fire|flames|scorched|heat)\\b", RegexOption.IGNORE_CASE)

    @Test
    fun `teleport pool has the eight captured lines`() {
        val random = CyclingRandom()
        val lines = collect(8, random) { RoyalTitansSpeech.teleport(random) }
        assertEquals(8, random.bound)
        assertEquals(8, lines.size)
    }

    @Test
    fun `survivor pool has the four captured lines`() {
        val random = CyclingRandom()
        val lines = collect(4, random) { RoyalTitansSpeech.survivor(random) }
        assertEquals(4, random.bound)
        assertEquals(4, lines.size)
    }

    @Test
    fun `blast charge pool is filtered per element`() {
        val fireRandom = CyclingRandom()
        val fire =
            collect(13, fireRandom) {
                RoyalTitansSpeech.blastCharge(TitanElement.Fire, fireRandom)
            }
        assertEquals(9, fireRandom.bound)
        assertEquals(9, fire.size)
        assertFalse(fire.any { iceWord.containsMatchIn(it) })

        val iceRandom = CyclingRandom()
        val ice =
            collect(13, iceRandom) {
                RoyalTitansSpeech.blastCharge(TitanElement.Ice, iceRandom)
            }
        assertEquals(9, iceRandom.bound)
        assertEquals(9, ice.size)
        assertFalse(ice.any { fireWord.containsMatchIn(it) })
        assertEquals(13, (fire + ice).size)
    }

    @Test
    fun `flavor pool is filtered per element`() {
        val fireRandom = CyclingRandom()
        val fire =
            collect(10, fireRandom) { RoyalTitansSpeech.flavor(TitanElement.Fire, fireRandom) }
        assertEquals(8, fireRandom.bound)
        assertEquals(8, fire.size)
        assertFalse(fire.any { iceWord.containsMatchIn(it) })

        val iceRandom = CyclingRandom()
        val ice =
            collect(10, iceRandom) { RoyalTitansSpeech.flavor(TitanElement.Ice, iceRandom) }
        assertEquals(9, iceRandom.bound)
        assertEquals(9, ice.size)
        assertFalse(ice.any { fireWord.containsMatchIn(it) })
        assertEquals(10, (fire + ice).size)
    }

    private fun collect(attempts: Int, random: CyclingRandom, pick: () -> String): Set<String> =
        (0 until attempts).mapTo(mutableSetOf()) { index ->
            random.value = index
            pick()
        }

    private class CyclingRandom : GameRandom {
        var value: Int = 0
        var bound: Int = 0

        override fun of(maxExclusive: Int): Int {
            bound = maxExclusive
            return value % maxExclusive
        }

        override fun of(minInclusive: Int, maxInclusive: Int): Int =
            minInclusive + of(maxInclusive - minInclusive + 1)

        override fun randomDouble(): Double = 0.0
    }
}

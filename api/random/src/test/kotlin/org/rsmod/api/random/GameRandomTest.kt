package org.rsmod.api.random

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GameRandomTest {
    private val highest =
        object : GameRandom {
            override fun of(maxExclusive: Int): Int = maxExclusive - 1

            override fun of(minInclusive: Int, maxInclusive: Int): Int = maxInclusive

            override fun randomDouble(): Double = 1.0
        }

    @Test
    fun `pick reaches the last value`() {
        assertEquals(2, highest.pick(1, 2))
        assertEquals(3, highest.pick(1, 2, 3))
        assertEquals(4, highest.pick(1, 2, 3, 4))
        assertEquals(5, highest.pick(1, 2, 3, 4, 5))
    }
}

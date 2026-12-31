package org.rsmod.content.bosses.spindel

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.random.GameRandom

class VenenatisDamageTest {
    @ParameterizedTest
    @CsvSource("false, 0, 35", "false, 2, 39", "true, 0, 0", "true, 2, 4", "true, 15, 30", "true, 16, 30")
    fun `spiderlings raise the max hit and only their part passes a prayer`(
        praying: Boolean,
        spiderlings: Int,
        maxDamage: Int,
    ) {
        val highest = mockk<GameRandom> { every { of(any<Int>(), any()) } answers { secondArg() } }
        assertEquals(maxDamage, rollVenenatisDamage(highest, 35, spiderlings, praying))
    }
}

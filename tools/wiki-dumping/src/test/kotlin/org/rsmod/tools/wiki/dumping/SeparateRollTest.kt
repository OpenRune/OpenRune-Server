package org.rsmod.tools.wiki.dumping

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SeparateRollTest {
    @Test
    fun `every item in a shared roll keeps its own wiki rate`() {
        val main = listOf(entry(128), entry(128), entry(128), entry(128))
        val uniques = List(3) { entry(381) }
        val supplies = List(3) { entry(2) }

        val (_, denominator, rolls) =
            GeneratedDropTableSpec.finalizeMainRolls(main + uniques + supplies, emptyList())

        assertEquals(128, denominator)
        assertEquals(
            listOf(Triple(3, 381, 3), Triple(1, 2, 1), Triple(1, 2, 1), Triple(1, 2, 1)),
            rolls.map { Triple(it.accessNumerator, it.accessDenominator, it.entries.size) },
        )
    }

    private fun entry(denominator: Int) =
        ResolvedDropEntry(
            obj = "obj.coins",
            quantity = "1",
            weight = 1,
            rollDenominator = denominator,
            wikiName = "Coins",
        )
}

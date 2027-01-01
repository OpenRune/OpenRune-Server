package dtx.rs

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PreRollTest {
    @Test
    fun `a hit replaces one main roll and the separate rolls that can miss`() {
        val table = dropTable(mainRolls = 2) { 1 outOf 1 rolls "unique" }

        repeat(ROLLS) {
            assertEquals(
                listOf("always", "bones", "main", "pet", "unique"),
                table.rollSorted(),
            )
        }
    }

    @Test
    fun `a miss leaves every other roll as it is`() {
        val table = dropTable(mainRolls = 2) { 0 outOf 1 rolls "unique" }
        val seen = List(ROLLS) { table.rollSorted() }.toSet()

        val base = listOf("always", "bones", "main", "main", "pet")
        assertEquals(setOf(base, base + "sometimes"), seen)
    }

    @Test
    fun `at most one entry hits and each keeps its own rate`() {
        val table =
            dropTable(mainRolls = 1) {
                30 outOf 100 rolls "a"
                20 outOf 100 rolls "b"
                10 outOf 100 rolls "c"
            }
        val samples = 200_000
        val hits = HashMap<String, Int>()
        repeat(samples) {
            val rolled = table.rollSorted().filter { it in setOf("a", "b", "c", "main") }
            assertEquals(1, rolled.size) { "expected one unique or one main drop, got $rolled" }
            hits.merge(rolled.single(), 1, Int::plus)
        }

        for ((drop, rate) in mapOf("a" to 0.3, "b" to 0.2, "c" to 0.1, "main" to 0.4)) {
            val actual = hits.getValue(drop).toDouble() / samples
            assertTrue(abs(actual - rate) < 0.01) { "$drop: expected $rate, got $actual" }
        }
    }

    private fun dropTable(
        mainRolls: Int,
        preRoll: RSPrerollTableBuilder<String, String>.() -> Unit,
    ): RSDropTable<String, String> =
        rsDropTable {
            guaranteed = rsGuaranteedTable { add("bones") }
            this.preRoll = rsPrerollTable(preRoll)
            separateRolls =
                rsPrerollTable {
                    1 outOf 1 rolls "always"
                    1 outOf 2 rolls "sometimes"
                }
            mainTable = rsWeightedTable(total = 1) { 1 weight "main" }
            tertiaries = rsTertiaryTable { 1 outOf 1 rolls "pet" }
            this.mainRolls = mainRolls
        }

    private fun RSDropTable<String, String>.rollSorted(): List<String> =
        when (val result = roll("player", ArgMap.Empty).flatten()) {
            is RollResult.Nothing -> emptyList()
            is RollResult.Single -> listOf(result.result)
            is RollResult.ListOf -> result.results.sorted()
        }

    private companion object {
        const val ROLLS = 500
    }
}

package org.rsmod.content.bosses.doom

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DoomLarvaeTest {
    @Test
    fun `a giant larva never hatches beside a living giant`() {
        for (delve in DoomDelve.LEVELS) {
            assertTrue(DoomLarvae.mayHatch(delve, giantsAlive = 0))
            assertEquals(!delve.giantLarva, DoomLarvae.mayHatch(delve, giantsAlive = 1))
        }
    }

    @Test
    fun `only delve eight and deeper hatch giants`() {
        assertEquals(listOf(8, 9), DoomDelve.LEVELS.filter { it.giantLarva }.map { it.level })
    }
}

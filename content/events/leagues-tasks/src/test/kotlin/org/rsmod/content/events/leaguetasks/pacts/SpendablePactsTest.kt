package org.rsmod.content.events.leaguetasks.pacts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SpendablePactsTest {
    @Test
    fun `earned points beyond the cap cannot be spent`() {
        assertEquals(1, spendablePacts(earned = 44, spent = 39))
        assertEquals(0, spendablePacts(earned = 44, spent = 40))
    }

    @Test
    fun `points below the cap are all spendable`() {
        assertEquals(5, spendablePacts(earned = 12, spent = 7))
        assertEquals(1, spendablePacts(earned = 40, spent = 39))
    }

    @Test
    fun `overspent saves have nothing left to spend`() {
        assertEquals(0, spendablePacts(earned = 44, spent = 41))
    }
}

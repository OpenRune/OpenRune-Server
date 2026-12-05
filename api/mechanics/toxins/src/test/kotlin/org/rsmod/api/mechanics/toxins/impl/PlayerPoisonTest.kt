package org.rsmod.api.mechanics.toxins.impl

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayerPoisonTest {
    @Test
    fun `starting damage maps to the minimum severity for that damage`() {
        assertEquals(36, PlayerPoison.severityForInitialDamage(8))
        assertEquals(26, PlayerPoison.severityForInitialDamage(6))
        assertEquals(16, PlayerPoison.severityForInitialDamage(4))
    }
}

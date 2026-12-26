package org.rsmod.content.skills.sailing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayerBoatsTest {
    @Test
    fun `boats owned grow with sailing level`() {
        assertEquals(1, PlayerBoats.allowed(1))
        assertEquals(1, PlayerBoats.allowed(14))
        assertEquals(2, PlayerBoats.allowed(15))
        assertEquals(3, PlayerBoats.allowed(50))
        assertEquals(4, PlayerBoats.allowed(78))
        assertEquals(5, PlayerBoats.allowed(99))
    }
}

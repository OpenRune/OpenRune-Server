package org.rsmod.content.other.setup

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DamageModifierTest {
    @Test
    fun `input becomes a percentage and bad input is refused`() {
        assertEquals(125, DamageModifier.parse("1.25"))
        assertEquals(115, DamageModifier.parse("1,15"))
        assertEquals(0, DamageModifier.parse("0"))
        for (bad in listOf("-0.5", "100.5", "NaN", "Infinity", "max")) {
            assertNull(DamageModifier.parse(bad), bad)
        }
    }

    @Test
    fun `damage is scaled, rounded down and kept within what a hitsplat can show`() {
        assertEquals(50, DamageModifier.scale(40, 125))
        assertEquals(12, DamageModifier.scale(10, 125))
        assertEquals(120, DamageModifier.scale(40, 300))
        assertEquals(0, DamageModifier.scale(40, 0))
        assertEquals(1, DamageModifier.scale(1, 50))
        assertEquals(0, DamageModifier.scale(0, 50))
        assertEquals(Short.MAX_VALUE.toInt(), DamageModifier.scale(1_000, 10_000))
    }
}

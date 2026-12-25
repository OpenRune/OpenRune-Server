package org.rsmod.api.combat.commons

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VorkathDragonfireTest {
    private fun cap(
        baseMax: Int = ACCURATE,
        prayer: Boolean = false,
        shield: Boolean = false,
        wyvern: Boolean = false,
        antifire: Boolean = false,
        superAntifire: Boolean = false,
    ): Int {
        val protections =
            DragonfireProtection.Protections(prayer, shield || wyvern, antifire, superAntifire)
        return DragonfireProtection.vorkathMaxHit(protections, wyvern, baseMax)
    }

    @Test
    fun `potions alone only take a flat amount off either roll`() {
        assertEquals(80, cap())
        assertEquals(50, cap(RESISTED))
        assertEquals(70, cap(antifire = true))
        assertEquals(40, cap(RESISTED, antifire = true))
        assertEquals(60, cap(superAntifire = true))
        assertEquals(30, cap(RESISTED, superAntifire = true))
    }

    @Test
    fun `prayer caps the breath at 30, less a potion`() {
        assertEquals(30, cap(prayer = true))
        assertEquals(30, cap(RESISTED, prayer = true))
        assertEquals(20, cap(prayer = true, antifire = true))
        assertEquals(10, cap(prayer = true, superAntifire = true))
    }

    @Test
    fun `a wyvern shield protects less than the other antifire shields`() {
        assertEquals(25, cap(wyvern = true))
        assertEquals(15, cap(wyvern = true, antifire = true))
        assertEquals(5, cap(wyvern = true, superAntifire = true))
        assertEquals(20, cap(shield = true))
        assertEquals(10, cap(shield = true, antifire = true))
        assertEquals(0, cap(shield = true, superAntifire = true))
    }

    @Test
    fun `prayer adds nothing on top of a shield`() {
        assertEquals(20, cap(prayer = true, shield = true))
        assertEquals(25, cap(prayer = true, wyvern = true))
    }

    private companion object {
        const val ACCURATE = 80
        const val RESISTED = 50
    }
}

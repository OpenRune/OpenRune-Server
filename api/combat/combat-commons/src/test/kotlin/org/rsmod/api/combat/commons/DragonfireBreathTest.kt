package org.rsmod.api.combat.commons

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.combat.commons.DragonfireProtection.DragonfireType
import org.rsmod.api.combat.commons.DragonfireProtection.Protections

/** The highest damage each breath can deal, after the potion's reduction. */
class DragonfireBreathTest {
    private fun worst(
        type: DragonfireType,
        baseMax: Int,
        protections: Protections,
        accurate: Boolean = true,
    ): Int {
        val breath = DragonfireProtection.resolve(type, protections, baseMax) { accurate }
        return (breath.maxHit - breath.reduction).coerceAtLeast(0)
    }

    @Test
    fun `a chromatic breath is weakened by a resist, a shield, a prayer and potions`() {
        val chromatic = { p: Protections, accurate: Boolean -> worst(DragonfireType.Chromatic, 50, p, accurate) }
        assertEquals(50, chromatic(Protections(), true))
        assertEquals(30, chromatic(Protections(), false))
        assertEquals(35, chromatic(ANTIFIRE, true))
        assertEquals(15, chromatic(ANTIFIRE, false))
        assertEquals(5, chromatic(SHIELD, true))
        assertEquals(10, chromatic(PRAYER, true))
        assertEquals(5, chromatic(SHIELD.copy(prayer = true), true))
        assertEquals(0, chromatic(SHIELD.copy(antifire = true), true))
        assertEquals(0, chromatic(PRAYER.copy(antifire = true), true))
        assertEquals(0, chromatic(SUPER, true))
    }

    @Test
    fun `a metal dragon's breath ignores the prayer`() {
        assertEquals(50, worst(DragonfireType.Metal, 50, PRAYER))
        assertEquals(35, worst(DragonfireType.Metal, 50, PRAYER.copy(antifire = true)))
        assertEquals(5, worst(DragonfireType.Metal, 50, SHIELD))
    }

    @Test
    fun `potions do nothing against the king black dragon's special breaths`() {
        assertEquals(50, worst(DragonfireType.KingBlackDragon, 65, ANTIFIRE))
        assertEquals(0, worst(DragonfireType.KingBlackDragon, 65, SHIELD.copy(antifire = true)))
        assertEquals(50, worst(DragonfireType.KingBlackDragonSpecial, 50, SUPER))
        assertEquals(10, worst(DragonfireType.KingBlackDragonSpecial, 50, SHIELD.copy(antifire = true)))
        assertEquals(15, worst(DragonfireType.KingBlackDragonSpecial, 50, PRAYER))
    }

    private companion object {
        val SHIELD = Protections(shield = true)
        val PRAYER = Protections(prayer = true)
        val ANTIFIRE = Protections(antifire = true)
        val SUPER = Protections(superAntifire = true)
    }
}

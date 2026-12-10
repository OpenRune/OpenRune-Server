package org.rsmod.api.combat.manager.bolts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BoltMathTest {

    @Test
    fun `ruby takes a fifth of current hitpoints capped at 100`() {
        assertEquals(60, BoltMath.rubyDamage(300, zaryte = false))
        assertEquals(100, BoltMath.rubyDamage(3400, zaryte = false))
    }

    @Test
    fun `zaryte raises ruby to 22 percent capped at 110`() {
        assertEquals(66, BoltMath.rubyDamage(300, zaryte = true))
        assertEquals(110, BoltMath.rubyDamage(3400, zaryte = true))
    }

    @Test
    fun `ruby costs a tenth of the attackers hitpoints and is unaffordable below ten`() {
        assertEquals(9, BoltMath.rubySelfCost(99))
        assertEquals(0, BoltMath.rubySelfCost(9))
    }

    @Test
    fun `diamond and onyx raise max hit by 15 and 20 percent or 26 and 32 with the zaryte`() {
        assertEquals(1.15, BoltMath.diamondMaxHitMultiplier(zaryte = false))
        assertEquals(1.26, BoltMath.diamondMaxHitMultiplier(zaryte = true))
        assertEquals(1.2, BoltMath.onyxMaxHitMultiplier(zaryte = false))
        assertEquals(1.32, BoltMath.onyxMaxHitMultiplier(zaryte = true))
    }

    @Test
    fun `opal adds a tenth of ranged level or a ninth with the zaryte`() {
        assertEquals(11, BoltMath.opalBonus(112, zaryte = false))
        assertEquals(12, BoltMath.opalBonus(112, zaryte = true))
    }

    @Test
    fun `pearl divides by 20 or 15 against fiery targets and 18 or 13 with the zaryte`() {
        assertEquals(3, BoltMath.pearlBonus(60, zaryte = false, fiery = false))
        assertEquals(4, BoltMath.pearlBonus(60, zaryte = false, fiery = true))
        assertEquals(3, BoltMath.pearlBonus(60, zaryte = true, fiery = false))
        assertEquals(4, BoltMath.pearlBonus(60, zaryte = true, fiery = true))
    }

    @Test
    fun `dragonstone adds 20 percent of ranged level or 22 with the zaryte`() {
        assertEquals(22, BoltMath.dragonstoneBonus(112, zaryte = false))
        assertEquals(24, BoltMath.dragonstoneBonus(112, zaryte = true))
    }

    @Test
    fun `onyx heals a quarter of the damage and emerald poison starts at 5 or 6`() {
        assertEquals(10, BoltMath.onyxHeal(40))
        assertEquals(5, BoltMath.emeraldPoison(zaryte = false))
        assertEquals(6, BoltMath.emeraldPoison(zaryte = true))
    }

    @Test
    fun `sapphire drains a twentieth of ranged capped at remaining prayer and restores half`() {
        assertEquals(4, BoltMath.sapphireDrain(99, zaryte = false, targetPrayer = 50))
        assertEquals(2, BoltMath.sapphireDrain(99, zaryte = false, targetPrayer = 2))
        assertEquals(5, BoltMath.sapphireDrain(99, zaryte = true, targetPrayer = 50))
        assertEquals(2, BoltMath.sapphireRestore(5))
    }

    @Test
    fun `sapphire against an npc restores an eighth of a tenth of its ranged level`() {
        assertEquals(3, BoltMath.sapphireNpcRestore(250))
        assertEquals(0, BoltMath.sapphireNpcRestore(79))
        assertEquals(1, BoltMath.sapphireNpcRestore(80))
    }

    @Test
    fun `jade dodge runs from -16 percent at agility 1 to 110 percent at 99`() {
        assertEquals(-160, BoltMath.jadeDodgePerMille(1))
        assertEquals(1100, BoltMath.jadeDodgePerMille(99))
        assertEquals(212, BoltMath.jadeDodgePerMille(30))
    }
}

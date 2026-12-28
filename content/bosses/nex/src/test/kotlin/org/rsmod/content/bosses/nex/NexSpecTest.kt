package org.rsmod.content.bosses.nex

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.bosses.spec.Condition

class NexSpecTest {

    @Test
    fun `nex spec and mage specs pass validation`() {
        nexSpec()
        fumusSpec()
        umbraSpec()
        cruorSpec()
        glaciesSpec()
    }

    @Test
    fun `phase transitions are driven by the mage deaths, not hp entry`() {
        val spec = nexSpec()
        assertTrue(spec.phases.values.all { it.entryHp == null })
    }

    @Test
    fun `every fight phase forces its special on the sixth attack`() {
        val spec = nexSpec()
        for (name in listOf("smoke", "shadow", "blood", "ice")) {
            val forced = spec.phases.getValue(name).forceAbilities.single()
            val condition = forced.condition as Condition.VarnIn
            assertEquals(SPECIAL_IN, condition.varn)
            assertEquals(SPECIAL_READY, condition.range.first)
        }
    }

    @Test
    fun `the four hp calls fire at 80 60 40 and 20 percent`() {
        val fractions =
            nexSpec().triggers.map { (it.condition as Condition.HpBelow).fraction }
        assertEquals(listOf(0.80, 0.60, 0.40, 0.20), fractions)
    }

    @Test
    fun `zaros forces a curse every fourth attack and has no special`() {
        val phase = nexSpec().phases.getValue("zaros")
        val forced = phase.forceAbilities.single()
        assertEquals(NexAbilities.ZAROS_CURSE, forced.ability)
        assertEquals(CURSE_EVERY, (forced.condition as Condition.VarnIn).range.first)
    }
}

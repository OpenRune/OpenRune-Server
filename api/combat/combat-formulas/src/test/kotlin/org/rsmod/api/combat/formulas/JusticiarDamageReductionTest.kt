package org.rsmod.api.combat.formulas

import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.combat.formulas.attributes.DamageReductionAttributes.DinhsBlock
import org.rsmod.api.combat.formulas.attributes.DamageReductionAttributes.ElysianProc
import org.rsmod.api.combat.formulas.attributes.DamageReductionAttributes.Justiciar
import org.rsmod.api.combat.formulas.maxhit.MaxHitOperations.applyDamageReductions

internal class JusticiarDamageReductionTest {
    @ParameterizedTest
    @CsvSource("60,300,39", "8,-36,5", "1,300,0", "0,300,0")
    fun `justiciar and elysian reduce the original hit`(damage: Int, bonus: Int, expected: Int) {
        assertEquals(expected, applyDamageReductions(damage, bonus, EnumSet.of(ElysianProc, Justiciar)))
    }

    @Test
    fun `either reduction works alone`() {
        assertEquals(45, applyDamageReductions(60, null, EnumSet.of(ElysianProc)))
        assertEquals(54, applyDamageReductions(60, 300, EnumSet.of(Justiciar)))
    }

    @Test
    fun `justiciar still reduces damage after dinhs block`() {
        assertEquals(44, applyDamageReductions(60, 300, EnumSet.of(DinhsBlock, Justiciar)))
    }
}

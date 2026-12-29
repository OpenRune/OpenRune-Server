package org.rsmod.api.combat.formulas

import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.combat.formulas.accuracy.ranged.RangedAccuracyOperations
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes
import org.rsmod.api.combat.formulas.attributes.CombatRangedAttributes

class RangedAccuracyOperationsTest {
    @ParameterizedTest
    @CsvSource("-100, false, 0", "200, false, 12900", "250, false, 14000", "350, true, 14000")
    fun `bound the twisted bow accuracy multiplier`(targetMagic: Int, xerician: Boolean, expected: Int) {
        val npcAttributes = EnumSet.noneOf(CombatNpcAttributes::class.java)
        if (xerician) {
            npcAttributes.add(CombatNpcAttributes.Xerician)
        }
        val roll =
            RangedAccuracyOperations.modifyAttackRoll(
                attackRoll = 10_000,
                targetMagic = targetMagic,
                targetDistance = 1,
                rangeAttributes = EnumSet.of(CombatRangedAttributes.TwistedBow),
                npcAttributes = npcAttributes,
            )
        assertEquals(expected, roll)
    }
}

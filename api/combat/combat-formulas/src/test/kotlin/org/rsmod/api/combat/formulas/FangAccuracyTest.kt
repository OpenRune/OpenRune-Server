package org.rsmod.api.combat.formulas

import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.combat.formulas.accuracy.AccuracyOperations
import org.rsmod.api.combat.formulas.accuracy.melee.MeleeAccuracyOperations
import org.rsmod.api.combat.formulas.attributes.CombatMeleeAttributes
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes

internal class FangAccuracyTest {
    @ParameterizedTest
    @CsvSource("true, 10000", "false, 3409")
    fun `fang stab respects guaranteed hit`(guaranteedHit: Boolean, expected: Int) {
        val attackRoll = 10
        val defenceRoll = 19
        val npcAttributes =
            if (guaranteedHit) {
                EnumSet.of(CombatNpcAttributes.GuaranteedHit)
            } else {
                EnumSet.noneOf(CombatNpcAttributes::class.java)
            }
        val meleeAttributes = EnumSet.of(CombatMeleeAttributes.OsmumtensFang, CombatMeleeAttributes.Stab)
        val hitChance = AccuracyOperations.calculateHitChance(attackRoll, defenceRoll, npcAttributes)
        val modified =
            MeleeAccuracyOperations.modifyHitChance(
                hitChance = hitChance,
                attackRoll = attackRoll,
                defenceRoll = defenceRoll,
                meleeAttributes = meleeAttributes,
                npcAttributes = npcAttributes,
            )

        assertEquals(expected, modified)
    }
}

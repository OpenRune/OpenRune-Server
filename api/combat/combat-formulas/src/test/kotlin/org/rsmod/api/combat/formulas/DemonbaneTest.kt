package org.rsmod.api.combat.formulas

import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.combat.formulas.accuracy.melee.MeleeAccuracyOperations
import org.rsmod.api.combat.formulas.attributes.CombatMeleeAttributes
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes
import org.rsmod.api.combat.formulas.attributes.CombatRangedAttributes
import org.rsmod.api.combat.formulas.maxhit.melee.MeleeMaxHitOperations
import org.rsmod.api.combat.formulas.maxhit.ranged.RangedMaxHitOperations

internal class DemonbaneTest {
    private val demon = EnumSet.of(CombatNpcAttributes.Demon)

    @ParameterizedTest
    @CsvSource("70, 1490", "100, 1700", "120, 1840", "200, 2400")
    fun `arclight accuracy scales with vulnerability`(vulnerability: Int, expected: Int) {
        val arclight = EnumSet.of(CombatMeleeAttributes.Arclight)
        assertEquals(
            expected,
            MeleeAccuracyOperations.modifyAttackRoll(1000, arclight, demon, vulnerability),
        )
    }

    @ParameterizedTest
    @CsvSource("70, 1035", "100, 1050", "120, 1060")
    fun `burning claws damage scales with vulnerability`(vulnerability: Int, expected: Int) {
        val claws = EnumSet.of(CombatMeleeAttributes.BurningClaws)
        assertEquals(
            expected,
            MeleeMaxHitOperations.modifyBaseDamage(1000, claws, demon, vulnerability),
        )
    }

    @ParameterizedTest
    @CsvSource("70, 136", "100, 145", "120, 151")
    fun `scorching bow on task adds its scaled bonus to the mask`(vulnerability: Int, expected: Int) {
        val bow = EnumSet.of(CombatRangedAttributes.ScorchingBow, CombatRangedAttributes.BlackMaskI)
        val npc = EnumSet.of(CombatNpcAttributes.Demon, CombatNpcAttributes.SlayerTask)
        assertEquals(
            expected,
            RangedMaxHitOperations.modifyBaseDamage(100, 0, bow, npc, vulnerability),
        )
    }
}

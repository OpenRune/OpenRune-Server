package org.rsmod.api.combat.formulas

import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.combat.formulas.accuracy.magic.MagicAccuracyOperations
import org.rsmod.api.combat.formulas.attributes.CombatSpellAttributes
import org.rsmod.api.combat.formulas.maxhit.magic.MagicMaxHitOperations

class TwinflameStaffBonusTest {
    @Test
    fun `smoke staff attribute gives standard spells ten percent accuracy`() {
        val withSmoke =
            spellAttrs(CombatSpellAttributes.StandardBook, CombatSpellAttributes.SmokeStaff)
        val withoutSmoke = spellAttrs(CombatSpellAttributes.StandardBook)
        val nonStandard = spellAttrs(CombatSpellAttributes.SmokeStaff)

        assertEquals(
            1100,
            MagicAccuracyOperations.modifySpellAttackRoll(1000, withSmoke),
        )
        assertEquals(
            1000,
            MagicAccuracyOperations.modifySpellAttackRoll(1000, withoutSmoke),
        )
        assertEquals(
            1000,
            MagicAccuracyOperations.modifySpellAttackRoll(1000, nonStandard),
        )
    }

    @Test
    fun `smoke staff attribute gives standard spells ten percent damage`() {
        val withSmoke =
            spellAttrs(CombatSpellAttributes.StandardBook, CombatSpellAttributes.SmokeStaff)
        val withoutSmoke = spellAttrs(CombatSpellAttributes.StandardBook)

        assertEquals(
            22,
            MagicMaxHitOperations.modifySpellBaseDamage(
                baseDamage = 20,
                sourceMagic = 99,
                sourceBaseMagicDmgBonus = 0,
                sourceMagicPrayerBonus = 0,
                spellAttributes = withSmoke,
            ),
        )
        assertEquals(
            20,
            MagicMaxHitOperations.modifySpellBaseDamage(
                baseDamage = 20,
                sourceMagic = 99,
                sourceBaseMagicDmgBonus = 0,
                sourceMagicPrayerBonus = 0,
                spellAttributes = withoutSmoke,
            ),
        )
    }

    private fun spellAttrs(vararg attrs: CombatSpellAttributes): EnumSet<CombatSpellAttributes> =
        EnumSet.noneOf(CombatSpellAttributes::class.java).apply { addAll(attrs) }
}

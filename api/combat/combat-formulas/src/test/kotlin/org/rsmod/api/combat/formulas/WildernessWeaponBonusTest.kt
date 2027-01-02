package org.rsmod.api.combat.formulas

import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.combat.formulas.accuracy.magic.MagicAccuracyOperations
import org.rsmod.api.combat.formulas.attributes.CombatMeleeAttributes
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes.Revenant
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes.SlayerTask
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes.Undead
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes.Wilderness
import org.rsmod.api.combat.formulas.attributes.CombatRangedAttributes
import org.rsmod.api.combat.formulas.attributes.CombatSpellAttributes
import org.rsmod.api.combat.formulas.attributes.CombatStaffAttributes
import org.rsmod.api.combat.formulas.maxhit.melee.MeleeMaxHitOperations
import org.rsmod.api.combat.formulas.maxhit.ranged.RangedMaxHitOperations

class WildernessWeaponBonusTest {
    private val target = EnumSet.of(Wilderness, Revenant, SlayerTask, Undead)

    /** The wiki adds the slayer helmet to the bow's bonus, and multiplies every other bonus. */
    @Test
    fun `ranged bonus stacks as on the wiki`() {
        assertEquals(150, ranged())
        assertEquals(165, ranged(CombatRangedAttributes.BlackMaskI))
        assertEquals(180, ranged(CombatRangedAttributes.SalveAmuletEi))
        assertEquals(180, ranged(CombatRangedAttributes.AmuletOfAvarice))
        assertEquals(
            180,
            ranged(CombatRangedAttributes.SalveAmuletEi, CombatRangedAttributes.BlackMaskI),
        )
    }

    @Test
    fun `melee bonus multiplies with every other bonus`() {
        assertEquals(180, melee())
        assertEquals(210, melee(CombatMeleeAttributes.BlackMask))
        assertEquals(216, melee(CombatMeleeAttributes.SalveAmuletE))
        assertEquals(216, melee(CombatMeleeAttributes.AmuletOfAvarice))
    }

    @Test
    fun `magic accuracy applies to every wilderness npc`() {
        val npc = EnumSet.of(Wilderness)
        val spell = EnumSet.of(CombatSpellAttributes.RevenantWeapon)
        val staff = EnumSet.of(CombatStaffAttributes.RevenantWeapon)

        assertEquals(1500, MagicAccuracyOperations.modifySpellAttackRoll(1000, 0, spell, npc))
        assertEquals(1500, MagicAccuracyOperations.modifyStaffAttackRoll(1000, staff, npc))
    }

    private fun ranged(vararg worn: CombatRangedAttributes): Int {
        val attributes = EnumSet.of(CombatRangedAttributes.RevenantWeapon, *worn)
        return RangedMaxHitOperations.modifyBaseDamage(100, targetMagic = 0, attributes, target)
    }

    private fun melee(vararg worn: CombatMeleeAttributes): Int {
        val attributes = EnumSet.of(CombatMeleeAttributes.RevenantWeapon, *worn)
        return MeleeMaxHitOperations.modifyBaseDamage(120, attributes, target)
    }
}

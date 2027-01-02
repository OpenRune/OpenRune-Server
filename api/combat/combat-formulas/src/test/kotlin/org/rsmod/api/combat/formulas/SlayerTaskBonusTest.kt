package org.rsmod.api.combat.formulas

import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.combat.formulas.accuracy.magic.MagicAccuracyOperations
import org.rsmod.api.combat.formulas.accuracy.melee.MeleeAccuracyOperations
import org.rsmod.api.combat.formulas.accuracy.ranged.RangedAccuracyOperations
import org.rsmod.api.combat.formulas.attributes.CombatMeleeAttributes
import org.rsmod.api.combat.formulas.attributes.CombatNpcAttributes
import org.rsmod.api.combat.formulas.attributes.CombatRangedAttributes
import org.rsmod.api.combat.formulas.attributes.CombatSpellAttributes
import org.rsmod.api.combat.formulas.attributes.CombatStaffAttributes
import org.rsmod.api.combat.formulas.maxhit.magic.MagicMaxHitOperations
import org.rsmod.api.combat.formulas.maxhit.melee.MeleeMaxHitOperations
import org.rsmod.api.combat.formulas.maxhit.ranged.RangedMaxHitOperations

class SlayerTaskBonusTest {
    @Test
    fun `melee gets a sixth more on task`() {
        val mask = EnumSet.of(CombatMeleeAttributes.BlackMask)
        val maskAndSalve = EnumSet.of(CombatMeleeAttributes.BlackMask, CombatMeleeAttributes.SalveAmuletE)
        for (modify in listOf(MeleeMaxHitOperations::modifyBaseDamage, MeleeAccuracyOperations::modifyAttackRoll)) {
            assertEquals(600, modify(600, mask, OFF_TASK))
            assertEquals(700, modify(600, mask, ON_TASK))
            assertEquals(720, modify(600, maskAndSalve, UNDEAD_ON_TASK))
        }
    }

    @Test
    fun `ranged gets 15 percent more on task`() {
        val mask = EnumSet.of(CombatRangedAttributes.BlackMaskI)
        val maskAndSalve = EnumSet.of(CombatRangedAttributes.BlackMaskI, CombatRangedAttributes.SalveAmuletEi)
        fun both(ranged: EnumSet<CombatRangedAttributes>, npc: EnumSet<CombatNpcAttributes>) =
            RangedMaxHitOperations.modifyBaseDamage(600, 1, ranged, npc) to
                RangedAccuracyOperations.modifyAttackRoll(600, 1, 1, ranged, npc)

        assertEquals(600 to 600, both(mask, OFF_TASK))
        assertEquals(690 to 690, both(mask, ON_TASK))
        assertEquals(720 to 720, both(maskAndSalve, UNDEAD_ON_TASK))
    }

    @Test
    fun `spells get 15 percent more on task`() {
        val mask = EnumSet.of(CombatSpellAttributes.BlackMaskI)
        val maskAndSalve = EnumSet.of(CombatSpellAttributes.BlackMaskI, CombatSpellAttributes.SalveAmuletEi)
        fun both(spell: EnumSet<CombatSpellAttributes>, npc: EnumSet<CombatNpcAttributes>) =
            MagicMaxHitOperations.modifySpellBaseDamage(600, 99, 0, 0, spell, npc) to
                MagicAccuracyOperations.modifySpellAttackRoll(600, 0, spell, npc)

        assertEquals(600 to 600, both(mask, OFF_TASK))
        assertEquals(690 to 690, both(mask, ON_TASK))
        assertEquals(720 to 720, both(maskAndSalve, UNDEAD_ON_TASK))
    }

    @Test
    fun `powered staves get 15 percent more on task`() {
        val mask = EnumSet.of(CombatStaffAttributes.BlackMaskI)
        val maskAndSalve = EnumSet.of(CombatStaffAttributes.BlackMaskI, CombatStaffAttributes.SalveAmuletEi)
        fun both(staff: EnumSet<CombatStaffAttributes>, npc: EnumSet<CombatNpcAttributes>) =
            MagicMaxHitOperations.modifyStaffBaseDamage(600, 0, 0, staff, npc) to
                MagicAccuracyOperations.modifyStaffAttackRoll(600, staff, npc)

        assertEquals(600 to 600, both(mask, OFF_TASK))
        assertEquals(690 to 690, both(mask, ON_TASK))
        assertEquals(720 to 720, both(maskAndSalve, UNDEAD_ON_TASK))
    }

    private companion object {
        val OFF_TASK: EnumSet<CombatNpcAttributes> = EnumSet.noneOf(CombatNpcAttributes::class.java)
        val ON_TASK: EnumSet<CombatNpcAttributes> = EnumSet.of(CombatNpcAttributes.SlayerTask)
        val UNDEAD_ON_TASK: EnumSet<CombatNpcAttributes> =
            EnumSet.of(CombatNpcAttributes.SlayerTask, CombatNpcAttributes.Undead)
    }
}

package org.rsmod.api.combat.commons

import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.styles.MagicAttackStyle
import org.rsmod.api.combat.commons.styles.MeleeAttackStyle
import org.rsmod.api.combat.commons.styles.RangedAttackStyle
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.combat.commons.types.RangedAttackType
import org.rsmod.game.inv.InvObj

public sealed class CombatAttack {
    public sealed class PlayerAttack : CombatAttack()

    public data class Melee(
        val weapon: InvObj?,
        val type: MeleeAttackType?,
        val style: MeleeAttackStyle?,
        val stance: CombatStance,
    ) : PlayerAttack()

    public data class Ranged(
        val weapon: InvObj,
        val type: RangedAttackType?,
        val style: RangedAttackStyle?,
    ) : PlayerAttack()

    public sealed class Magic : PlayerAttack()

    public data class Spell(val weapon: InvObj?, val spell: MagicSpell, val defensive: Boolean) :
        Magic()

    public data class Staff(val weapon: InvObj, val style: MagicAttackStyle?) : Magic()

    public sealed class NpcAttack : CombatAttack()

    public data class NpcMelee(
        val type: MeleeAttackType?,
        val defence: NpcDefenceRoll = NpcDefenceRoll.SameStyle,
    ) : NpcAttack()

    public data class NpcRanged(
        val type: RangedAttackType,
        val defence: NpcDefenceRoll = NpcDefenceRoll.SameStyle,
    ) : NpcAttack()

    public data class NpcMagic(
        val maxHit: Int,
        val defence: NpcDefenceRoll = NpcDefenceRoll.SameStyle,
    ) : NpcAttack()

    /** The player defence an npc attack rolls against when it is not the style it deals. */
    public enum class NpcDefenceRoll {
        SameStyle,
        Ranged,
        Magic,
    }
}

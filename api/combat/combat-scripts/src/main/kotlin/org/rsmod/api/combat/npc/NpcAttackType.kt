package org.rsmod.api.combat.npc

import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.CombatAttack.NpcDefenceRoll
import org.rsmod.api.combat.commons.CombatAttack.NpcMagic
import org.rsmod.api.combat.commons.CombatAttack.NpcMelee
import org.rsmod.api.combat.commons.CombatAttack.NpcRanged
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.combat.commons.types.RangedAttackType
import org.rsmod.api.config.refs.params
import org.rsmod.game.entity.Npc

private val CRUSH = NpcMelee(MeleeAttackType.Crush)

internal fun Npc.resolveNpcAttack(): CombatAttack.NpcAttack {
    val category = visType.paramOrNull(params.npc_attack_type) ?: return CRUSH
    // `maxHit = 0` defers max-hit resolution to the npc's magic stats in [NvPCombat].
    return when {
        category.isType("category.attacktype_stab") -> NpcMelee(MeleeAttackType.Stab)
        category.isType("category.attacktype_slash") -> NpcMelee(MeleeAttackType.Slash)
        category.isType("category.attacktype_light") -> NpcRanged(RangedAttackType.Light)
        category.isType("category.attacktype_standard") -> NpcRanged(RangedAttackType.Standard)
        category.isType("category.attacktype_heavy") -> NpcRanged(RangedAttackType.Heavy)
        category.isType("category.attacktype_magic") -> NpcMagic(maxHit = 0)
        category.isType("category.attacktype_magical_melee") ->
            NpcMelee(MeleeAttackType.Crush, NpcDefenceRoll.Magic)
        category.isType("category.attacktype_ranged_melee") ->
            NpcMelee(MeleeAttackType.Crush, NpcDefenceRoll.Ranged)
        category.isType("category.attacktype_magical_ranged") ->
            NpcRanged(RangedAttackType.Standard, NpcDefenceRoll.Magic)
        category.isType("category.attacktype_ranged_magic") ->
            NpcMagic(maxHit = 0, defence = NpcDefenceRoll.Ranged)
        else -> CRUSH
    }
}

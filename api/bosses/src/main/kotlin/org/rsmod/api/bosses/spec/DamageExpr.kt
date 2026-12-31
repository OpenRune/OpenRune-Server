package org.rsmod.api.bosses.spec

import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

sealed interface DamageExpr {
    data class Custom(val roll: (npc: Npc, target: Player) -> Int) : DamageExpr

    data class Fixed(val value: Int) : DamageExpr
    data class Roll(val range: IntRange) : DamageExpr

    data class Accuracy(
        val on: DamageExpr,
        val miss: DamageExpr = Fixed(0),
        val meleeAttackType: MeleeAttackType? = null,
        val kind: AccuracyKind = AccuracyKind.ByHitType,
    ) : DamageExpr
    data class PercentOfTargetHp(val fraction: Double) : DamageExpr
    data class Min(val a: DamageExpr, val b: DamageExpr) : DamageExpr
    data class Max(val a: DamageExpr, val b: DamageExpr) : DamageExpr

    data class NpcMaxHit(
        val meleeAttackType: MeleeAttackType? = null,
        val scale: Double = 1.0,
        val minHit: Int = 0,
        val stats: HitType? = null,
    ) : DamageExpr
}

enum class AccuracyKind {
    /** Rolls the accuracy that matches the hit's [HitType]; [HitType.Typeless] always lands. */
    ByHitType,

    /** The npc's ranged attack roll against the target's magic defence roll. */
    MagicalRanged,

    /** The npc's magic attack roll against the target's magic defence, whatever the hit's type. */
    Magic,

    /** The npc's ranged attack roll against the target's ranged defence, whatever the hit's type. */
    Ranged,

    /** The npc's magic attack roll against the target's ranged defence roll. */
    RangedMagic,

    /** The npc's melee attack roll against the target's ranged defence roll. */
    RangedMelee,

    /** The npc's melee attack roll against the target's magic defence roll. */
    MagicalMelee,
}

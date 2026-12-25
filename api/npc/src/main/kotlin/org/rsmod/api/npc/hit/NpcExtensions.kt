package org.rsmod.api.npc.hit

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.HitmarkTypeGroup
import dev.openrune.types.ItemServerType
import org.rsmod.api.config.refs.done.BaseHitmarkGroups
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.modifier.StandardNpcHitModifier
import org.rsmod.api.npc.hit.processor.NpcHitProcessor
import org.rsmod.api.npc.hit.processor.StandardNpcHitProcessor
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType

/* Standard hit functions. */
/**
 * Queues a hit dealt by [source] with an impact cycle delay of [delay] before the hit is displayed
 * and health is deducted from the npc.
 *
 * _[modifier] is applied immediately when this function is called (via [NpcHitModifier.modify]).
 * This means that effects like npc prayer protection reducing damage are handled at this point and
 * **not** on impact._
 *
 * **Notes:**
 * - [StandardNpcHitProcessor] is invoked when the cycle [delay] completes and the hit takes effect.
 *   It is responsible for reducing this [Npc]'s health, triggering the associated `onNpcHit`
 *   scripts, displaying the hitsplat, and handling other related mechanics.
 * - Though the hit is immediately modified, an accurate [Hit] representation of what will be dealt
 *   after the [delay] cycle **cannot be guaranteed**. This is because npc hit processing can
 *   further modify the hit in certain cases, such as when a npc is restricted from falling below a
 *   specific health threshold during a particular "phase." Be mindful of this when using the
 *   returned [Hit] instance.
 * - If you need an **accurate** [Hit] representation, use the [Hit] instance provided in `onNpcHit`
 *   scripts rather than the value returned by this function.
 *
 * @param damage The initial damage intended for this [Npc]. This value may change based on various
 *   factors from [modifier] and [StandardNpcHitProcessor].
 * @param hitmark The hitmark group used for the visual hitsplat. See [BaseHitmarkGroups] or
 *   reference [hitmark_groups] for a list of available hitmark groups.
 * @param sourceWeapon An optional [ItemServerType] reference of a "weapon" used by the [source]
 *   that hit modifiers and/or processors can use for specialized logic. Typically unnecessary when
 *   [source] is an [Npc], though there may be niche use cases.
 * @param sourceSecondary Similar to [sourceWeapon], except this refers to objs that are **not** the
 *   primary weapon, such as ammunition for ranged attacks or objs tied to magic spells.
 * @param modifier An [NpcHitModifier] used to adjust damage and other hit properties. Usually,
 *   you'd want to inject the default `NpcHitModifier` as such:
 * ```
 * class Foo @Inject constructor(val npcHitModifier: NpcHitModifier)
 * ```
 *
 * _This defaults to [StandardNpcHitModifier]._
 *
 * @see [BaseHitmarkGroups]
 */
public fun Npc.queueHit(
    source: Npc,
    delay: Int,
    type: HitType,
    damage: Int,
    modifier: NpcHitModifier,
    hitmark: HitmarkTypeGroup = visHitmark(),
    sourceWeapon: ItemServerType? = null,
    sourceSecondary: ItemServerType? = null,
): Hit {
    val builder =
        InternalNpcHits.createBuilder(
            source = source,
            type = type,
            damage = damage,
            righthand = sourceWeapon,
            secondaryObj = sourceSecondary,
            hitmark = hitmark,
            clientDelay = 0,
        )
    return modifyAndQueueHit(delay, builder, modifier)
}

/**
 * Queues a hit dealt by [source] with an impact cycle delay of [delay] before the hit is displayed
 * and health is deducted from the npc.
 *
 * _[modifier] is applied immediately when this function is called (via [NpcHitModifier.modify]).
 * This means that effects like npc prayer protection reducing damage are handled at this point and
 * **not** on impact._
 *
 * **Notes:**
 * - The [Hit.righthandObj] is implicitly set based on the `righthand` obj equipped in [Player.worn]
 *   for [source]. This behavior is not configurable to ensure consistency across systems such as
 *   [modifier] and other processors.
 * - [StandardNpcHitProcessor] is invoked when the cycle [delay] completes and the hit takes effect.
 *   It is responsible for reducing this [Npc]'s health, triggering the associated `onNpcHit`
 *   scripts, displaying the hitsplat, and handling other related mechanics.
 * - Though the hit is immediately modified, an accurate [Hit] representation of what will be dealt
 *   after the [delay] cycle **cannot be guaranteed**. This is because npc hit processing can
 *   further modify the hit in certain cases, such as when a npc is restricted from falling below a
 *   specific health threshold during a particular "phase." Be mindful of this when using the
 *   returned [Hit] instance.
 * - If you need an **accurate** [Hit] representation, use the [Hit] instance provided in `onNpcHit`
 *   scripts rather than the value returned by this function.
 *
 * @param damage The initial damage intended for this [Npc]. This value may change based on various
 *   factors from [modifier] and [StandardNpcHitProcessor].
 * @param hitmark The hitmark group used for the visual hitsplat. See [BaseHitmarkGroups] or
 *   reference [hitmark_groups] for a list of available hitmark groups.
 * @param specific If `true`, only [source] will see the hitsplat; this does not affect actual
 *   damage calculations.
 * @param sourceSecondary The "secondary" obj used in the attack by [source]. If the hit is from a
 *   ranged attack, this should be set to the ammunition obj (if applicable). If the attack is from
 *   a magic spell, this should be the associated spell obj.
 * @param modifier An [NpcHitModifier] used to adjust damage and other hit properties. Usually,
 *   you'd want to inject the default `NpcHitModifier` as such:
 * ```
 * class Foo @Inject constructor(val npcHitModifier: NpcHitModifier)
 * ```
 *
 * _This defaults to [StandardNpcHitModifier]._
 *
 * @see [BaseHitmarkGroups]
 */
public fun Npc.queueHit(
    source: Player,
    delay: Int,
    type: HitType,
    damage: Int,
    modifier: NpcHitModifier,
    hitmark: HitmarkTypeGroup = visHitmark(),
    specific: Boolean = false,
    sourceSecondary: ItemServerType? = null,
): Hit {
    val builder =
        InternalNpcHits.createBuilder(
            source = source,
            type = type,
            damage = damage,
            secondaryObj = sourceSecondary,
            hitmark = hitmark,
            clientDelay = 0,
            specific = specific,
        )
    return modifyAndQueueHit(delay, builder, modifier)
}

/**
 * Queues a hit that does not originate from either a [Player] or an [Npc], with an impact cycle
 * delay of [delay] before the hit is displayed and health is deducted from the npc.
 *
 * _[modifier] is applied immediately when this function is called (via [NpcHitModifier.modify]).
 * This means that effects like npc prayer protection reducing damage are handled at this point and
 * **not** on impact._
 *
 * **Notes:**
 * - [StandardNpcHitProcessor] is invoked when the cycle [delay] completes and the hit takes effect.
 *   It is responsible for reducing this [Npc]'s health, triggering the associated `onNpcHit`
 *   scripts, displaying the hitsplat, and handling other related mechanics.
 * - Though the hit is immediately modified, an accurate [Hit] representation of what will be dealt
 *   after the [delay] cycle **cannot be guaranteed**. This is because npc hit processing can
 *   further modify the hit in certain cases, such as when a npc is restricted from falling below a
 *   specific health threshold during a particular "phase." Be mindful of this when using the
 *   returned [Hit] instance.
 * - If you need an **accurate** [Hit] representation, use the [Hit] instance provided in `onNpcHit`
 *   scripts rather than the value returned by this function.
 *
 * @param damage The initial damage intended for this [Npc]. This value may change based on various
 *   factors from [modifier] and [StandardNpcHitProcessor].
 * @param hitmark The hitmark group used for the visual hitsplat. See [BaseHitmarkGroups] or
 *   reference [hitmark_groups] for a list of available hitmark groups.
 * @param modifier An [NpcHitModifier] used to adjust damage and other hit properties. Usually,
 *   you'd want to inject the default `NpcHitModifier` as such:
 * ```
 * class Foo @Inject constructor(val npcHitModifier: NpcHitModifier)
 * ```
 *
 * _This defaults to [StandardNpcHitModifier]._
 *
 * @see [BaseHitmarkGroups]
 */
public fun Npc.queueHit(
    delay: Int,
    type: HitType,
    damage: Int,
    modifier: NpcHitModifier,
    hitmark: HitmarkTypeGroup = visHitmark(),
): Hit {
    val builder =
        InternalNpcHits.createBuilder(
            type = type,
            damage = damage,
            righthand = null,
            secondaryObj = null,
            hitmark = hitmark,
            clientDelay = 0,
        )
    return modifyAndQueueHit(delay, builder, modifier)
}

/**
 * Returns the current [HitmarkTypeGroup] for this npc based on its [Npc.visType] params:
 * `hitmark_lit`, `hitmark_tint`, and `hitmark_max`.
 *
 * If the params are not explicitly set, they default to the equivalent of the hitmark types in
 * [BaseHitmarkGroups.regular_damage].
 *
 * The result is cached to avoid creating a new instance every time. The cached value stays accurate
 * because [Npc.cachedHitmark] is reset automatically when needed (e.g., on respawn, transmog,
 * etc.).
 */
public fun Npc.visHitmark(): HitmarkTypeGroup {
    val current = cachedHitmark
    if (current != null) {
        return current
    }
    val lit = RSCM.getReverseMapping(RSCMType.HITMARK, visType.param(params.hitmark_lit).id)
    val tint = RSCM.getReverseMapping(RSCMType.HITMARK, visType.param(params.hitmark_tint).id)
    val max = RSCM.getReverseMapping(RSCMType.HITMARK, visType.param(params.hitmark_max).id)
    val hitmark = HitmarkTypeGroup(lit, tint, max)
    this.cachedHitmark = hitmark
    return hitmark
}

public fun Npc.isStyleImmuneTo(type: HitType): Boolean =
    when (type) {
        HitType.Melee -> vars["varn.immune_melee"] == 1
        HitType.Ranged -> vars["varn.immune_ranged"] == 1
        HitType.Magic -> vars["varn.immune_magic"] == 1
        HitType.Typeless -> false
    }

/**
 * The percentage of a [type] hit this npc negates. `varn.immune_*` means it cannot be hit that way
 * at all, whatever the [penetration]. `varn.protect_*` is a percentage from an overhead prayer, which
 * [penetration] takes away from.
 */
public fun Npc.styleReduction(type: HitType, penetration: Int = 0): Int {
    if (isStyleImmuneTo(type)) {
        return FULL_STYLE_PROTECTION
    }
    val protection =
        when (type) {
            HitType.Melee -> vars["varn.protect_melee"]
            HitType.Ranged -> vars["varn.protect_ranged"]
            HitType.Magic -> vars["varn.protect_magic"]
            HitType.Typeless -> 0
        }
    return (protection - penetration).coerceIn(0, FULL_STYLE_PROTECTION)
}

public const val FULL_STYLE_PROTECTION: Int = 100

private fun Npc.modifyAndQueueHit(delay: Int, builder: HitBuilder, modifier: NpcHitModifier): Hit {
    modifier.modify(builder, this)
    val hit = builder.build()
    queue("queue.hit", delay.coerceAtLeast(1), hit)
    return hit
}

/* Hit modifier helper functions. */
private fun NpcHitModifier.modify(builder: HitBuilder, target: Npc): Unit = builder.modify(target)

/* Hit processor helper functions. */
internal fun NpcHitProcessor.process(access: StandardNpcAccess, hit: Hit) {
    access.process(hit)
}

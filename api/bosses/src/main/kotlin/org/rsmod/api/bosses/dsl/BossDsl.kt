package org.rsmod.api.bosses.dsl

import dev.openrune.types.HitmarkTypeGroup
import dev.openrune.types.NpcMode
import org.rsmod.api.bosses.spec.*
import org.rsmod.api.bosses.validation.SpecValidator
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@DslMarker annotation class BossDsl

fun boss(vararg npcTypes: String, block: BossSpecBuilder.() -> Unit): BossSpec =
    BossSpecBuilder(npcTypes.toList()).apply(block).build()

@BossDsl
class BossSpecBuilder(private val npcTypes: List<String>) {
    init {
        require(npcTypes.isNotEmpty()) { "A boss spec must declare at least one npc type." }
    }

    private var stats = BossStats()
    private val abilities = mutableMapOf<String, Effect>()
    private val abilityAttackDelays = mutableMapOf<String, Int>()
    private val phases = mutableMapOf<String, PhaseSpec>()
    private val triggers = mutableListOf<TriggerSpec>()
    private val hitReactions = mutableListOf<HitReaction>()
    private val incomingRules = mutableListOf<IncomingRule>()
    private val timers = mutableListOf<TimerSpec>()
    private var personalHp: PersonalHpSpec? = null
    private var ambient = false

    fun stats(attackRate: Int = 4) {
        stats = BossStats(attackRate)
    }

    /**
     * Runs the spec every tick from the npc's spawn instead of from its AI turn, with no player
     * target: phases, timers and attacks advance whether or not anyone is near. The npc never
     * targets or retaliates. Abilities, timers and phase entries run without a current target,
     * so anything aimed at one must sit inside an `onEach(...)`; validation rejects the rest.
     */
    fun ambient() {
        ambient = true
    }

    /** See [PersonalHpSpec]. */
    fun personalHp(
        maxHitpoints: Int,
        hpVarbit: String? = null,
        onDeath: AbilityRef? = null,
        headbar: String? = null,
    ) {
        personalHp = PersonalHpSpec(maxHitpoints, hpVarbit, onDeath?.name, headbar)
    }

    fun ability(name: String, block: AbilityBuilder.() -> Unit): AbilityRef {
        val builder = AbilityBuilder().apply(block)
        return ability(name, builder.build(), builder.attackDelay)
    }

    fun ability(name: String, effect: Effect, attackDelay: Int? = null): AbilityRef {
        abilities[name] = effect
        if (attackDelay != null) abilityAttackDelays[name] = attackDelay else abilityAttackDelays -= name
        return AbilityRef(name)
    }

    fun phase(
        name: String,
        entryHp: Double? = null,
        transmog: String? = null,
        lockMovement: Boolean = false,
        exitAfter: Int? = null,
        nextPhase: String? = null,
        idleAnim: String? = null,
        attackRate: Int? = null,
        keepFacingLock: Boolean = false,
        block: PhaseBuilder.() -> Unit,
    ): PhaseRef {
        val builder = PhaseBuilder(name).apply(block)
        phases[name] =
            PhaseSpec(
                name = name,
                entryHp = entryHp,
                transmog = transmog,
                lockMovement = lockMovement,
                exitAfter = exitAfter,
                nextPhase = nextPhase,
                idleAnim = idleAnim,
                attackRate = attackRate ?: builder.attackRate,
                entry = builder.entry,
                selector = builder.selector,
                forceAbilities = builder.forceAbilities,
                timers = builder.timers,
                keepFacingLock = keepFacingLock,
            )
        return PhaseRef(name)
    }

    fun every(ticks: Int, effect: Effect, skipWhileBusy: Boolean = false) {
        timers += TimerSpec(ticks..ticks, effect, skipWhileBusy)
    }

    fun every(ticks: IntRange, effect: Effect, skipWhileBusy: Boolean = false) {
        timers += TimerSpec(ticks, effect, skipWhileBusy)
    }

    fun triggers(block: TriggerBuilder.() -> Unit) {
        TriggerBuilder(triggers).apply(block)
    }

    /** See [HitReaction]. */
    fun onIncomingHit(
        ability: AbilityRef,
        withObj: List<String> = emptyList(),
        requires: Condition = Condition.Always,
    ) {
        hitReactions += HitReaction(Effect.Run(ability.name), withObj, requires)
    }

    /** Ordered, first-match rules for player hits landing on the boss; see [IncomingRule]. */
    fun incoming(block: IncomingRulesBuilder.() -> Unit) {
        IncomingRulesBuilder(incomingRules).apply(block)
    }

    fun build(): BossSpec {
        val spec =
            BossSpec(
                npcTypes,
                stats,
                abilities,
                phases,
                triggers,
                hitReactions,
                incomingRules,
                abilityAttackDelays,
                timers,
                personalHp,
                ambient,
            )
        val errors = SpecValidator.validate(spec)
        if (errors.isNotEmpty()) {
            throw IllegalStateException(
                "Boss spec invalid for '${npcTypes.joinToString()}':\n" +
                    errors.joinToString("\n") { " - ${it.message}" }
            )
        }
        return spec
    }
}

/**
 * Call-style hit DSL: `hit { damage(0..25).roll(); type(Melee) }` (also on [ProjectileBuilder]).
 */
@BossDsl
class HitBuilder internal constructor() {
    private var damageExpr: DamageExpr? = null
    private var hitType: HitType? = null
    var target: TargetExpr = TargetExpr.CurrentTarget
    var delay: Int = 0
    private var spotanimSpot: String? = null
    private var spotanimHeight: Int = 0
    private var spotanimDelay: Int? = null
    private var spotanimUnlessPraying: Boolean = false
    private var spotanimOnAccuracy: Boolean = false
    private var spotanimSoundSynth: String? = null
    private var spotanimSoundRadius: Int = 1
    private var penetrationPercent: Int = 0
    private var penetrationWhen: Condition? = null
    private var hazardHit: Boolean = false
    private var resolveOnImpactFlag: Boolean = false
    private var reactOnLandingFlag: Boolean = false
    private var reactFlag: Boolean = true
    private var retaliateFlag: Boolean = false
    private var missSpot: String? = null
    private var missSpotHeight: Int? = null
    private var missSoundSynth: String? = null
    private var impactSoundSynth: String? = null
    private var hitSoundSynth: String? = null
    private var onHitEffect: Effect? = null
    private var onHitEvenOnMiss: Boolean = false
    private var lifestealPercent: Int = 0
    private var lifestealSplat: Boolean = false

    fun damage(expr: DamageExpr) {
        damageExpr = expr
    }

    /** Inclusive roll range; finish with [DamageRangeStep.roll] or [DamageRangeStep.random]. */
    fun damage(range: IntRange): DamageRangeStep = DamageRangeStep(this, range)

    fun type(t: HitType) {
        hitType = t
    }

    /**
     * Plays [spot] on the resolved target(s) when the hit lands, e.g. a magic impact graphic. By
     * default only on a non-zero hit; with [unlessPraying], whenever the target isn't praying
     * against this hit's type; with [onAccuracy], whenever the accuracy roll passes, even on a 0.
     */
    fun spotanim(
        spot: String,
        height: Int = 0,
        delay: Int? = null,
        unlessPraying: Boolean = false,
        onAccuracy: Boolean = false,
    ) {
        spotanimSpot = spot
        spotanimHeight = height
        spotanimDelay = delay
        spotanimUnlessPraying = unlessPraying
        spotanimOnAccuracy = onAccuracy
    }

    /** Plays [synth] to everyone within [radius] of the target, together with [spotanim]. */
    fun spotanimSound(synth: String, radius: Int = 1) {
        spotanimSoundSynth = synth
        spotanimSoundRadius = radius
    }

    /** Percentage (0-100) of a protection prayer's block this hit ignores, optionally only [whenever]. */
    fun penetration(percent: Int, whenever: Condition? = null) {
        penetrationPercent = percent
        penetrationWhen = whenever
    }

    /** Environmental damage: no retaliation and no defend anim. */
    fun hazard() {
        hazardHit = true
    }

    fun resolveOnImpact() {
        resolveOnImpactFlag = true
    }

    fun reactOnLanding() {
        reactOnLandingFlag = true
    }

    /**
     * Plays [spot] when the hit rolls 0, or with `onAccuracy` when the accuracy roll fails;
     * [height] defaults to the hit spotanim's height.
     */
    fun missSpotanim(spot: String, height: Int? = null) {
        missSpot = spot
        missSpotHeight = height
    }

    /** Plays [synth] to the target under the same condition as [missSpotanim]. */
    fun missSound(synth: String) {
        missSoundSynth = synth
    }

    /** Plays [synth] to the target as the projectile arrives, whatever the hit rolls. */
    fun impactSound(synth: String) {
        impactSoundSynth = synth
    }

    fun hitSound(synth: String) {
        hitSoundSynth = synth
    }

    fun onHit(effect: Effect, evenOnMiss: Boolean = false) {
        onHitEffect = effect
        onHitEvenOnMiss = evenOnMiss
    }

    fun lifesteal(percent: Int, showHitsplat: Boolean = false) {
        lifestealPercent = percent
        lifestealSplat = showHitsplat
    }

    /** No defend anim and, unless [retaliate], no auto-retaliation either. */
    fun noReaction(retaliate: Boolean = false) {
        reactFlag = false
        retaliateFlag = retaliate
    }

    internal fun commitDamage(expr: DamageExpr) {
        damageExpr = expr
    }

    internal fun build(): Effect.Hit =
        Effect.Hit(
            target = target,
            damage =
                requireNotNull(damageExpr) {
                    "hit { } requires damage(…), e.g. damage(0..25).roll() or damage((0..25).roll())"
                },
            type = requireNotNull(hitType) { "hit { } requires type(…)" },
            delay = delay,
            spotanim = spotanimSpot,
            spotanimHeight = spotanimHeight,
            spotanimDelay = spotanimDelay,
            penetration = penetrationPercent,
            missSpotanim = missSpot,
            missSpotanimHeight = missSpotHeight,
            missSound = missSoundSynth,
            impactSound = impactSoundSynth,
            hitSound = hitSoundSynth,
            onHit = onHitEffect,
            onHitEvenOnMiss = onHitEvenOnMiss,
            lifesteal = lifestealPercent,
            lifestealHitsplat = lifestealSplat,
            spotanimUnlessPraying = spotanimUnlessPraying,
            spotanimOnAccuracy = spotanimOnAccuracy,
            spotanimSound = spotanimSoundSynth,
            spotanimSoundRadius = spotanimSoundRadius,
            penetrationWhen = penetrationWhen,
            hazard = hazardHit,
            resolveOnImpact = resolveOnImpactFlag,
            reactOnLanding = reactOnLandingFlag,
            react = reactFlag,
            retaliate = retaliateFlag,
        )
}

@BossDsl
class DamageRangeStep
internal constructor(private val builder: HitBuilder, private val range: IntRange) {
    fun roll() {
        builder.commitDamage(DamageExpr.Roll(range))
    }

    /** Same as [roll] (random value in [range] when the hit resolves). */
    fun random() {
        builder.commitDamage(DamageExpr.Roll(range))
    }
}

@BossDsl
class AbilityBuilder {
    private val effects = mutableListOf<Effect>()

    /**
     * Ticks from this ability's start to the next attack, replacing the attack rate for that gap;
     * null keeps the attack rate. Only applies when the attack loop starts the ability, not when
     * another ability `run`s it.
     */
    var attackDelay: Int? = null

    fun anim(seq: String, delay: Int = 0) {
        effects += Effect.Anim(seq, delay)
    }

    fun idleAnim(seq: String) {
        effects += Effect.IdleAnim(seq)
    }

    fun clearIdleAnim() {
        effects += Effect.IdleAnim(null)
    }

    fun resetAnim() {
        effects += Effect.ResetAnim
    }

    fun forceNext(ability: AbilityRef) {
        effects += Effect.ForceNext(ability.name)
    }

    /** Plays [spot] on the caster (the boss npc itself), not on the target. */
    fun spotanim(
        spot: String,
        height: Int = 0,
        delay: Int = 0,
        slot: Int = 0,
        target: TargetExpr? = null,
    ) {
        effects += Effect.Spotanim(spot, height, delay, slot, target)
    }

    fun say(text: String) {
        effects += Effect.Say(text)
    }

    fun sound(synth: String, radius: Int = 10, loops: Int = 1) {
        effects += Effect.Sound(synth, radius, loops = loops)
    }

    fun soundTo(synth: String, target: TargetExpr = TargetExpr.CurrentTarget, loops: Int = 1, delay: Int = 0) {
        effects += Effect.SoundTo(synth, target, loops, delay)
    }

    fun delay(ticks: Int) {
        effects += Effect.Delay(ticks)
    }

    fun wait(ticks: Int) {
        effects += Effect.Wait(ticks)
    }

    fun faceTarget() {
        effects += Effect.FaceTarget
    }

    fun faceTile(at: TargetExpr.Single) {
        effects += Effect.FaceTile(at)
    }

    fun broadcastInArea(text: String, radius: Int = 15) {
        effects += Effect.Broadcast(text, radius)
    }

    fun camShake(axis: CamShakeAxis, random: Int, amplitude: Int = 0, rate: Int = 0, radius: Int = 15) {
        effects += Effect.CamShake(axis, random, amplitude, rate, radius)
    }

    fun message(text: String, target: TargetExpr = TargetExpr.CurrentTarget) {
        effects += Effect.Message(text, target)
    }

    fun run(ability: String) {
        effects += Effect.Run(ability)
    }

    fun run(ability: AbilityRef) {
        effects += Effect.Run(ability.name)
    }

    fun setVarn(varn: String, value: Int) {
        effects += org.rsmod.api.bosses.dsl.setVarn(varn, value)
    }

    fun setVarn(varn: String, value: VarExpr) {
        effects += org.rsmod.api.bosses.dsl.setVarn(varn, value)
    }

    fun addVarn(varn: String, delta: Int, max: Int? = null) {
        effects += org.rsmod.api.bosses.dsl.addVarn(varn, delta, max)
    }

    fun interrupt() {
        effects += Effect.Interrupt
    }

    fun nextAttackIn(ticks: Int) {
        effects += Effect.NextAttackIn(ticks)
    }

    fun headbar(headbar: String, fromPercent: Int, toPercent: Int, cycles: Int) {
        effects += Effect.Headbar(headbar, fromPercent, toPercent, cycles)
    }

    fun clearHeadbar(headbar: String) {
        effects += Effect.ClearHeadbar(headbar)
    }

    fun headIcon(slot: Int, graphic: Int, index: Int) {
        effects += Effect.HeadIcon(slot, graphic, index)
    }

    fun clearHeadIcon(slot: Int) {
        effects += Effect.ClearHeadIcon(slot)
    }

    fun lockMovement() {
        effects += Effect.LockMovement(true)
    }

    fun unlockMovement() {
        effects += Effect.LockMovement(false)
    }

    fun healSelf(amount: Int) {
        effects += Effect.HealSelf(amount)
    }

    fun transitionTo(phase: String) {
        effects += Effect.TransitionTo(phase)
    }

    fun transitionTo(phase: PhaseRef) {
        effects += Effect.TransitionTo(phase.name)
    }

    fun poison(damage: Int, chance: Int = 1, outOf: Int = 1) {
        effects += Effect.Poison(damage, chance, outOf)
    }

    fun poison(damage: Int, odds: Odds) {
        effects += Effect.Poison(damage, odds.chance, odds.outOf)
    }

    fun venom(chance: Int = 1, outOf: Int = 1) {
        effects += Effect.Venom(chance, outOf)
    }

    fun venom(odds: Odds) {
        effects += Effect.Venom(odds.chance, odds.outOf)
    }

    fun freeze(ticks: Int, chance: Int = 1, outOf: Int = 1) {
        effects += Effect.Freeze(ticks, chance, outOf)
    }

    fun freeze(ticks: Int, odds: Odds) {
        effects += Effect.Freeze(ticks, odds.chance, odds.outOf)
    }

    fun disablePrayers(overheadsOnly: Boolean = false) {
        effects += Effect.DisablePrayers(overheadsOnly)
    }

    fun statDrain(block: StatDrainBuilder.() -> Unit) {
        effects += StatDrainBuilder().apply(block).build()
    }

    fun statDrain(vararg stats: String, amount: Int, chance: Int = 1, outOf: Int = 1) {
        effects += Effect.StatDrain(stats.map { StatDrainEntry(it, amount, chance, outOf) })
    }

    fun statDrain(stats: List<String>, amount: Int, chance: Int = 1, outOf: Int = 1) {
        effects += Effect.StatDrain(stats.map { StatDrainEntry(it, amount, chance, outOf) })
    }

    fun statDrain(vararg stats: String, amount: Int, odds: Odds) {
        effects +=
            Effect.StatDrain(stats.map { StatDrainEntry(it, amount, odds.chance, odds.outOf) })
    }

    fun statDrain(stats: List<String>, amount: Int, odds: Odds) {
        effects +=
            Effect.StatDrain(stats.map { StatDrainEntry(it, amount, odds.chance, odds.outOf) })
    }

    fun include(effect: Effect) {
        effects += effect
    }

    fun hit(
        damage: DamageExpr,
        type: HitType,
        target: TargetExpr = TargetExpr.CurrentTarget,
        delay: Int = 0,
    ) {
        effects += Effect.Hit(target, damage, type, delay)
    }

    fun hit(block: HitBuilder.() -> Unit) {
        effects += HitBuilder().apply(block).build()
    }

    fun projectile(
        spotanim: String,
        travel: String? = null,
        config: ProjectileConfig? = null,
        target: TargetExpr = TargetExpr.CurrentTarget,
        launch: String? = null,
        impact: String? = null,
        hit: Effect.Hit? = null,
        resolveOnImpact: Boolean = false,
        onImpact: Effect? = null,
        from: TargetExpr.Single? = null,
        impactRounding: ImpactRounding = ImpactRounding.Down,
        landing: LandingFx? = null,
        onImpactWithHit: Boolean = false,
        launchSound: Effect.Sound? = null,
    ) {
        effects +=
            Effect.Projectile(
                spotanim,
                travel,
                config,
                target,
                launch,
                impact,
                hit,
                resolveOnImpact,
                onImpact,
                from,
                impactRounding,
                landing,
                onImpactWithHit,
                launchSound,
            )
    }

    /**
     * Block form of [projectile]; set [ProjectileBuilder.spotanim] and optional fields, then
     * [ProjectileBuilder.hit].
     */
    fun projectile(block: ProjectileBuilder.() -> Unit) {
        val built = ProjectileBuilder().apply(block).build()
        effects += built
    }

    @BossDsl
    class ProjectileBuilder internal constructor() {
        var spotanim: String? = null
        var travel: String? = null
        var config: ProjectileConfig? = null
        var target: TargetExpr = TargetExpr.CurrentTarget
        var launch: String? = null
        var impact: String? = null
        var resolveOnImpact: Boolean = false
        var onImpact: Effect? = null
        var from: TargetExpr.Single? = null
        var impactRounding: ImpactRounding = ImpactRounding.Down
        var landing: LandingFx? = null
        var onImpactWithHit: Boolean = false
        var launchSound: Effect.Sound? = null
        private var hitPayload: Effect.Hit? = null

        fun hit(
            damage: DamageExpr,
            type: HitType,
            hitTarget: TargetExpr = TargetExpr.CurrentTarget,
            delay: Int = 0,
        ) {
            hitPayload = Effect.Hit(hitTarget, damage, type, delay)
        }

        fun hit(block: HitBuilder.() -> Unit) {
            hitPayload = HitBuilder().apply(block).build()
        }

        internal fun build(): Effect.Projectile =
            Effect.Projectile(
                spotanim = requireNotNull(spotanim) { "projectile { } requires spotanim = \"…\"" },
                travel = travel,
                config = config,
                target = target,
                launch = launch,
                impact = impact,
                hit = hitPayload,
                resolveOnImpact = resolveOnImpact,
                onImpact = onImpact,
                from = from,
                impactRounding = impactRounding,
                landing = landing,
                onImpactWithHit = onImpactWithHit,
                launchSound = launchSound,
            )
    }

    fun tileAoE(
        tiles: (Npc, Player) -> Collection<CoordGrid>,
        telegraph: TelegraphSpec? = null,
        damage: DamageExpr,
        type: HitType,
    ) {
        effects += Effect.TileAoE(tiles, telegraph, damage, type)
    }

    fun bleed(
        duration: Int,
        movingDamage: DamageExpr,
        applyDamage: DamageExpr? = null,
        stillDamage: DamageExpr? = null,
        stillInterval: Int = 0,
        hitmark: HitmarkTypeGroup = hitmark_groups.regular_damage,
        onApply: Effect? = null,
        onMovingHit: Effect? = null,
    ) {
        effects +=
            Effect.Bleed(
                duration,
                movingDamage,
                applyDamage,
                stillDamage,
                stillInterval,
                hitmark,
                onApply,
                onMovingHit,
            )
    }

    fun summon(
        npc: String,
        count: Int = 1,
        radius: Int = 3,
        centeredOn: TargetExpr.Single = TargetExpr.Self,
        mode: NpcMode? = null,
        duration: Int = 100,
        onSummon: String? = null,
        onSummonParams: Any? = null,
        owned: Boolean = false,
    ) {
        effects +=
            Effect.Summon(
                npc = npc,
                count = count,
                radius = radius,
                centeredOn = centeredOn,
                mode = mode,
                duration = duration,
                onSummon = onSummon,
                onSummonParams = onSummonParams,
                owned = owned,
            )
    }

    /**
     * Telegraphed, dodgeable area attack (falling rocks/debris). See [Effect.Debris]. A [telegraph]
     * spotanim marks each tile, then after [windup] ticks players still standing on a marked tile take
     * [damage]. Tiles target every player within [targetRadius] of the boss plus random scatter within
     * [scatterRadius], totaling a value drawn from [count].
     */
    fun debris(
        telegraph: String,
        damage: DamageExpr,
        type: HitType = HitType.Typeless,
        impact: String? = null,
        windup: Int = 3,
        targetRadius: Int = 15,
        scatterRadius: Int = 5,
        count: IntRange = 1..1,
        center: TargetExpr.Single = TargetExpr.Self,
    ) {
        effects +=
            Effect.Debris(
                telegraph,
                damage,
                type,
                impact,
                windup,
                targetRadius,
                scatterRadius,
                count,
                center,
            )
    }

    fun build(): Effect = if (effects.size == 1) effects.first() else Effect.Sequence(effects)
}

@BossDsl
class PhaseBuilder(private val name: String) {
    var entry: String? = null

    var attackRate: Int? = null
    var selector: Selector = Selector.WeightedRandom()
    internal val forceAbilities = mutableListOf<ForcedAbility>()
    internal val timers = mutableListOf<TimerSpec>()

    fun every(ticks: Int, effect: Effect, skipWhileBusy: Boolean = false) {
        timers += TimerSpec(ticks..ticks, effect, skipWhileBusy)
    }

    fun every(ticks: IntRange, effect: Effect, skipWhileBusy: Boolean = false) {
        timers += TimerSpec(ticks, effect, skipWhileBusy)
    }

    fun forceEvery(period: Int, ability: String) {
        forceAbilities += ForcedAbility(period, ability)
    }

    fun forceEvery(period: Int, ability: AbilityRef) {
        forceAbilities += ForcedAbility(period, ability.name)
    }

    fun forceEveryAttacks(min: Int, max: Int, ability: String) {
        forceAbilities += ForcedAbility(period = 0, ability = ability, attackMin = min, attackMax = max)
    }

    fun forceEveryAttacks(min: Int, max: Int, ability: AbilityRef) {
        forceAbilities += ForcedAbility(period = 0, ability = ability.name, attackMin = min, attackMax = max)
    }

    fun forceWhen(condition: Condition, ability: String, once: Boolean = false) {
        forceAbilities += ForcedAbility(period = 0, ability = ability, condition = condition, once = once)
    }

    fun forceWhen(condition: Condition, ability: AbilityRef, once: Boolean = false) {
        forceWhen(condition, ability.name, once)
    }

    fun weightedSelectorRandom(block: WeightedRandomBuilder.() -> Unit) {
        selector = weightedRandom(block)
    }

    fun rotationSelector(block: RotationBuilder.() -> Unit) {
        selector = rotation(block)
    }
}

@BossDsl
class IncomingRulesBuilder internal constructor(private val rules: MutableList<IncomingRule>) {
    fun rule(condition: Condition, block: IncomingActionsBuilder.() -> Unit) {
        rules += IncomingRule(condition, IncomingActionsBuilder().apply(block).actions)
    }
}

@BossDsl
class IncomingActionsBuilder internal constructor() {
    internal val actions = mutableListOf<IncomingAction>()

    fun cap(max: Int, style: HitType? = null) {
        actions += IncomingAction.Cap(max, style)
    }

    fun scalePercent(percent: Int, style: HitType? = null) {
        actions += IncomingAction.ScalePercent(percent, style)
    }

    fun divideMinOne(divisor: Int, style: HitType? = null) {
        actions += IncomingAction.DivideMinOne(divisor, style)
    }

    fun floorPercentOfMaxHit(percent: Int, style: HitType) {
        actions += IncomingAction.FloorPercentOfMaxHit(percent, style)
    }

    /** The hit takes everything the boss has left, e.g. a spell that always kills it. */
    fun lethal(style: HitType? = null) {
        actions += IncomingAction.Lethal(style)
    }

    fun run(ability: AbilityRef) {
        actions += IncomingAction.Run(Effect.Run(ability.name))
    }
}

@BossDsl
class TriggerBuilder(private val triggers: MutableList<TriggerSpec>) {
    fun on(c: Condition): Condition = c

    infix fun Condition.runs(effect: Effect) {
        triggers += TriggerSpec(this, effect)
    }
}

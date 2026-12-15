package org.rsmod.api.bosses.dsl

import dev.openrune.types.HitmarkTypeGroup
import dev.openrune.types.NpcMode
import org.rsmod.api.bosses.spec.*
import org.rsmod.api.combat.commons.types.MeleeAttackType as EngineMeleeAttackType
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

fun anim(seq: String, delay: Int = 0): Effect = Effect.Anim(seq, delay)

fun idleAnim(seq: String): Effect = Effect.IdleAnim(seq)

fun clearIdleAnim(): Effect = Effect.IdleAnim(null)

fun resetAnim(): Effect = Effect.ResetAnim

fun forceNext(ability: AbilityRef): Effect = Effect.ForceNext(ability.name)

/** Plays [spot] on the caster (the boss npc itself), not on the target. */
fun spotanim(
    spot: String,
    height: Int = 0,
    delay: Int = 0,
    slot: Int = 0,
    target: TargetExpr? = null,
): Effect = Effect.Spotanim(spot, height, delay, slot, target)
fun say(text: String): Effect = Effect.Say(text)
fun sound(synth: String, radius: Int = 10, at: TargetExpr.Single? = null, delay: Int = 0): Effect =
    Effect.Sound(synth, radius, at, delay)

fun soundTo(synth: String, target: TargetExpr = TargetExpr.CurrentTarget, loops: Int = 1, delay: Int = 0): Effect =
    Effect.SoundTo(synth, target, loops, delay)
fun delay(ticks: Int): Effect = Effect.Delay(ticks)

fun wait(ticks: Int): Effect = Effect.Wait(ticks)

fun camShake(axis: CamShakeAxis, random: Int, amplitude: Int = 0, rate: Int = 0, radius: Int = 15): Effect =
    Effect.CamShake(axis, random, amplitude, rate, radius)

fun camShake(axis: CamShakeAxis, random: IntRange, target: TargetExpr, amplitude: Int = 0, rate: Int = 0): Effect =
    Effect.CamShake(axis, random.first, amplitude, rate, target = target, randomMax = random.last)

fun camReset(target: TargetExpr = TargetExpr.CurrentTarget): Effect = Effect.CamReset(target)

/** With [private], only the current target sees it. */
fun mapSpotanim(
    spot: String,
    at: TargetExpr.Single,
    height: Int = 0,
    delay: Int = 0,
    private: Boolean = false,
): Effect = Effect.MapSpotanim(spot, at, height, delay, private = private)

fun mapSpotanim(
    spot: String,
    at: TargetExpr.Single,
    delay: VarExpr,
    height: Int = 0,
    private: Boolean = false,
): Effect = Effect.MapSpotanim(spot, at, height, delayExpr = delay, private = private)

/** Plays [spot] on the player(s) [target] resolves to, without a hit. */
fun spotanimOn(target: TargetExpr, spot: String, height: Int = 0, delay: Int = 0, slot: Int = 0): Effect =
    Effect.Spotanim(spot, height, delay, slot, target)

fun scale(a: VarExpr, mul: Int, div: Int): VarExpr = VarExpr.Scale(a, mul, div)

fun manhattan(a: TargetExpr.Single, b: TargetExpr.Single): VarExpr = VarExpr.Manhattan(a, b)

fun distanceToFootprint(tile: TargetExpr.Single): VarExpr = VarExpr.DistanceToFootprint(tile)

fun nearestPlayer(area: Area): TargetExpr.Single = TargetExpr.NearestPlayer(area)

fun playersInExcept(area: Area, except: TargetExpr.Single): TargetExpr.Multi =
    TargetExpr.PlayersInExcept(area, except)

fun tileInFootprint(tile: TargetExpr.Single): Condition = Condition.TileInFootprint(tile)

fun message(text: String, target: TargetExpr = TargetExpr.CurrentTarget): Effect =
    Effect.Message(text, target)
fun sequence(vararg e: Effect): Effect = Effect.Sequence(e.toList())
fun parallel(vararg e: Effect): Effect = Effect.Parallel(e.toList())
fun repeat(times: Int, gap: Int = 0, effect: Effect): Effect = Effect.Repeat(times..times, effect, gap)

fun repeat(times: IntRange, gap: Int = 0, effect: Effect): Effect = Effect.Repeat(times, effect, gap)
fun whenever(condition: Condition, then: Effect, otherwise: Effect = Effect.NoOp): Effect =
    Effect.Whenever(condition, then, otherwise)
fun onEach(targets: TargetExpr, effect: Effect): Effect = Effect.OnEach(targets, effect)

fun choose(selector: Selector, branches: Map<String, Effect>): Effect = Effect.Choose(selector, branches)

/** Runs one of [options], picked uniformly at random. */
fun oneOf(vararg options: Effect): Effect = oneOf(options.toList())

/** Runs [effect] with a 1 in [oneIn] chance. */
fun chance(oneIn: Int, effect: Effect): Effect = oneOf(listOf(effect) + List(oneIn - 1) { Effect.NoOp })

fun oneOf(options: List<Effect>): Effect {
    val keys = options.indices.map(Int::toString)
    val selector = Selector.WeightedRandom(keys.map { WeightedRef(it) })
    return Effect.Choose(selector, keys.zip(options).toMap())
}
fun run(ability: String): Effect = Effect.Run(ability)

fun run(ability: AbilityRef): Effect = Effect.Run(ability.name)

fun transitionTo(phase: String): Effect = Effect.TransitionTo(phase)

fun transitionTo(phase: PhaseRef): Effect = Effect.TransitionTo(phase.name)
fun external(handler: String, params: Any? = null, at: TargetExpr.Single? = null): Effect =
    Effect.External(handler, params, at)

fun hit(
    damage: DamageExpr,
    type: HitType,
    target: TargetExpr = TargetExpr.CurrentTarget,
    delay: Int = 0,
): Effect.Hit = Effect.Hit(target, damage, type, delay)

fun hit(block: HitBuilder.() -> Unit): Effect.Hit = HitBuilder().apply(block).build()

/** Inclusive rolled damage; use in `hit { damage((0..25).roll()); … }` or with [HitBuilder.damage]. */
fun IntRange.roll(): DamageExpr.Roll = DamageExpr.Roll(this)

/** Alias of [roll] for boss hit specs. */
fun IntRange.randomRoll(): DamageExpr.Roll = DamageExpr.Roll(this)

fun npcMaxHit(
    meleeAttackType: MeleeAttackType? = null,
    scale: Double = 1.0,
    minHit: Int = 0,
): DamageExpr.NpcMaxHit = DamageExpr.NpcMaxHit(meleeAttackType, scale, minHit)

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
    impactLead: Int = 0,
): Effect =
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
        impactLead,
    )

fun tileAoE(
    tiles: (Npc, Player) -> Collection<CoordGrid>,
    telegraph: TelegraphSpec? = null,
    damage: DamageExpr,
    type: HitType,
): Effect = Effect.TileAoE(tiles, telegraph, damage, type)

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
): Effect =
    Effect.Debris(telegraph, damage, type, impact, windup, targetRadius, scatterRadius, count, center)

fun bleed(
    duration: Int,
    movingDamage: DamageExpr,
    applyDamage: DamageExpr? = null,
    stillDamage: DamageExpr? = null,
    stillInterval: Int = 0,
    hitmark: HitmarkTypeGroup = hitmark_groups.regular_damage,
    onApply: Effect? = null,
    onMovingHit: Effect? = null,
): Effect =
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
    behaviour: Effect? = null,
): Effect =
    Effect.Summon(npc, count, radius, centeredOn, mode, duration, onSummon, onSummonParams, owned, behaviour)

fun varn(name: String): VarExpr = VarExpr.Varn(name)

operator fun VarExpr.plus(other: VarExpr): VarExpr = VarExpr.Plus(this, other)

operator fun VarExpr.plus(delta: Int): VarExpr = VarExpr.Plus(this, VarExpr.Const(delta))

infix fun VarExpr.atMost(cap: VarExpr): VarExpr = VarExpr.Min(this, cap)

infix fun VarExpr.atMost(cap: Int): VarExpr = VarExpr.Min(this, VarExpr.Const(cap))

infix fun VarExpr.atLeast(floor: VarExpr): VarExpr = VarExpr.Max(this, floor)

infix fun VarExpr.atLeast(floor: Int): VarExpr = VarExpr.Max(this, VarExpr.Const(floor))

fun setVarn(varn: String, value: Int): Effect = Effect.SetVarn(varn, VarExpr.Const(value))

fun setVarn(varn: String, value: VarExpr): Effect = Effect.SetVarn(varn, value)

fun addVarn(varn: String, delta: Int, max: Int? = null): Effect {
    val sum = VarExpr.Varn(varn) + delta
    return Effect.SetVarn(varn, if (max != null) sum atMost max else sum)
}

/** The current target's [varbit], for use in a [VarExpr]. */
fun playerVar(varbit: String): VarExpr = VarExpr.PlayerVar(varbit)

fun setPlayerVar(varbit: String, value: Int): Effect = Effect.SetPlayerVar(varbit, VarExpr.Const(value))

fun setPlayerVar(varbit: String, value: VarExpr): Effect = Effect.SetPlayerVar(varbit, value)

/** Adds [delta] to the target's [varbit], clamped to [min]..[max]. */
fun addPlayerVar(varbit: String, delta: Int, min: Int = 0, max: Int = Int.MAX_VALUE): Effect =
    Effect.SetPlayerVar(varbit, ((playerVar(varbit) + delta) atMost max) atLeast min)

fun switch(varn: String, vararg cases: Pair<Int, Effect>, otherwise: Effect = Effect.NoOp): Effect =
    Effect.Switch(varn, cases.toMap(), otherwise)

/** Runs `cases[value]` for [varn]'s current value; handy for ladders built from a list. */
fun switch(varn: String, cases: List<Effect>, otherwise: Effect = Effect.NoOp): Effect =
    Effect.Switch(varn, cases.withIndex().associate { (i, e) -> i to e }, otherwise)

fun interrupt(): Effect = Effect.Interrupt

fun nextAttackIn(ticks: Int): Effect = Effect.NextAttackIn(ticks)

fun headbar(headbar: String, fromPercent: Int, toPercent: Int, cycles: Int): Effect =
    Effect.Headbar(headbar, fromPercent, toPercent, cycles)

fun clearHeadbar(headbar: String): Effect = Effect.ClearHeadbar(headbar)

fun headIcon(slot: Int, graphic: Int, index: Int): Effect = Effect.HeadIcon(slot, graphic, index)

fun clearHeadIcon(slot: Int): Effect = Effect.ClearHeadIcon(slot)

fun lockMovement(): Effect = Effect.LockMovement(true)

fun unlockMovement(): Effect = Effect.LockMovement(false)

fun invulnerable(): Effect = Effect.Invulnerable(true)

fun vulnerable(): Effect = Effect.Invulnerable(false)

fun healSelf(amount: Int): Effect = Effect.HealSelf(VarExpr.Const(amount))

fun healSelf(amount: VarExpr): Effect = Effect.HealSelf(amount)

fun healBoss(amount: VarExpr): Effect = Effect.HealBoss(amount)

fun setBodyModels(vararg models: String): Effect = Effect.SetBodyModels(models.toList())

fun showOps(): Effect = Effect.ShowOps(true)

fun hideOps(): Effect = Effect.ShowOps(false)

fun fromVar(value: VarExpr): DamageExpr = DamageExpr.FromVar(value)

val CasterHpLost: VarExpr = VarExpr.CasterHpLost

fun retire(): Effect = Effect.Retire

val HitDamage: VarExpr = VarExpr.HitDamage

fun area(sw: TargetExpr.Single, ne: TargetExpr.Single): Area = Area(sw, ne)

fun randomFreeTiles(area: Area, count: IntRange): TileSet = TileSet.RandomFree(area, count)

fun tilesUnderPlayers(area: Area): TileSet = TileSet.UnderPlayers(area)

fun nearestFreeTiles(tiles: List<TargetExpr.Single>, area: Area, searchRadius: Int): TileSet =
    TileSet.Nearest(tiles, area, searchRadius)

fun customTiles(
    area: Area,
    tiles: (npc: Npc, target: Player, random: GameRandom) -> List<CoordGrid>,
): TileSet = TileSet.Custom(area, tiles)

fun customTilesAt(
    area: Area,
    at: TargetExpr.Single,
    tiles: (npc: Npc, at: CoordGrid, random: GameRandom) -> List<CoordGrid>,
): TileSet = TileSet.CustomAt(area, at, tiles)

fun takeTiles(tiles: TileSet, count: Int): TileSet = TileSet.Take(tiles, count)

operator fun TileSet.plus(other: TileSet): TileSet = TileSet.Plus(this, other)

operator fun TileSet.minus(other: TileSet): TileSet = TileSet.Minus(this, other)

fun offset(of: TargetExpr.Single, dx: Int, dz: Int): TargetExpr.Single =
    TargetExpr.Offset(of, dx, dz)

fun customTile(tile: (npc: Npc, target: Player) -> CoordGrid): TargetExpr.Single =
    TargetExpr.Custom(tile)

fun onTiles(tiles: TileSet, effect: Effect): Effect = Effect.OnTiles(tiles, effect)

fun withTile(name: String, tile: TargetExpr.Single, effect: Effect): Effect =
    Effect.WithTile(name, tile, effect)

fun withTiles(name: String, tiles: TileSet, effect: Effect): Effect =
    Effect.WithTiles(name, tiles, effect)

fun tile(name: String): TargetExpr.Single = TargetExpr.Bound(name)

fun bound(name: String): TileSet = TileSet.Bound(name)

fun randomOf(name: String): TargetExpr.Single = TargetExpr.RandomOfBound(name)

fun tilesEmpty(name: String): Condition = Condition.TilesEmpty(name)

fun chance(chance: Int, outOf: Int): Condition = Condition.Chance(chance, outOf)

fun tilesInFootprint(name: String): Condition = Condition.TilesInFootprint(name)

fun hitStyle(type: HitType): Condition = Condition.HitStyle(type)

fun hitDemonbane(): Condition = Condition.HitDemonbane

fun hitDamageAtLeast(damage: Int): Condition = Condition.HitDamageAtLeast(damage)

fun after(ticks: Int, effect: Effect, requireAlive: Boolean = true): Effect =
    Effect.After(ticks, effect, requireAlive)

fun spawnLoc(
    loc: String,
    at: TargetExpr.Single,
    angle: Int = 0,
    blockPlayersOnly: Boolean = false,
    onStand: Effect? = null,
    randomAngle: Boolean = false,
): Effect = Effect.SpawnLoc(loc, at, angle, blockPlayersOnly, onStand, randomAngle)

fun removeLoc(at: TargetExpr.Single): Effect = Effect.RemoveLoc(at)

fun locAnim(at: TargetExpr.Single, anim: String): Effect = Effect.LocAnim(at, anim)

fun knockback(anim: String, within: Area): Effect = Effect.Knockback(anim, within)

fun hitNpcs(
    on: List<TargetExpr.Single>,
    damage: DamageExpr,
    type: HitType = HitType.Typeless,
    delay: Int = 1,
    selfDamage: DamageExpr? = null,
    includeSelf: Boolean = true,
    npcTypes: List<String>? = null,
): Effect = Effect.HitNpcs(on, damage, type, delay, selfDamage, includeSelf, npcTypes)

fun playersIn(area: Area): TargetExpr.Multi = TargetExpr.PlayersIn(area)

fun playersOn(tile: TargetExpr.Single): TargetExpr.Multi = TargetExpr.PlayersOn(tile)

fun varnIs(varn: String, value: Int): Condition = Condition.VarnIn(varn, value..value)

fun varnAtLeast(varn: String, value: Int): Condition = Condition.VarnIn(varn, value..Int.MAX_VALUE)

fun varnExpired(varn: String): Condition = Condition.VarnExpired(varn)

fun phaseTicksAtLeast(ticks: Int): Condition = Condition.PhaseTicksAtLeast(ticks)

val Now: VarExpr = VarExpr.Now

fun bearingTo(to: TargetExpr.Single, from: TargetExpr.Single = TargetExpr.Centre): VarExpr =
    VarExpr.BearingTo(to, from)

fun toward(from: TargetExpr.Single, to: TargetExpr.Single, distance: Double): TargetExpr.Single =
    TargetExpr.Toward(from, to, distance)

fun targetWithin(distance: Int, of: TargetExpr.Single = TargetExpr.Centre): Condition =
    Condition.TargetWithin(distance, of)

fun targetInArc(bearingVarn: String, offset: Int = 0, halfArc: Int): Condition =
    Condition.TargetInArc(bearingVarn, offset, halfArc)

fun lastAbility(ability: String): Condition = Condition.LastAbility(ability)

fun lastAbility(ability: AbilityRef): Condition = Condition.LastAbility(ability.name)

operator fun Condition.not(): Condition = Condition.Not(this)

fun transmog(to: String, durationTicks: Int): Effect = Effect.Transmog(to, durationTicks)
fun poison(damage: Int, chance: Int = 1, outOf: Int = 1): Effect = Effect.Poison(damage, chance, outOf)

fun poison(damage: Int, odds: Odds): Effect = Effect.Poison(damage, odds.chance, odds.outOf)

fun venom(chance: Int = 1, outOf: Int = 1): Effect = Effect.Venom(chance, outOf)

fun venom(odds: Odds): Effect = Effect.Venom(odds.chance, odds.outOf)

fun freeze(ticks: Int, chance: Int = 1, outOf: Int = 1): Effect = Effect.Freeze(ticks, chance, outOf)

fun freeze(ticks: Int, odds: Odds): Effect = Effect.Freeze(ticks, odds.chance, odds.outOf)

fun disablePrayers(overheadsOnly: Boolean = false): Effect = Effect.DisablePrayers(overheadsOnly)
fun statDrain(block: StatDrainBuilder.() -> Unit): Effect = StatDrainBuilder().apply(block).build()

fun statDrain(vararg stats: String, amount: Int, chance: Int = 1, outOf: Int = 1): Effect =
    Effect.StatDrain(stats.map { StatDrainEntry(it, amount, chance, outOf) })

fun statDrain(stats: List<String>, amount: Int, chance: Int = 1, outOf: Int = 1): Effect =
    Effect.StatDrain(stats.map { StatDrainEntry(it, amount, chance, outOf) })

fun statDrain(stats: List<String>, amount: Int, odds: Odds): Effect =
    Effect.StatDrain(stats.map { StatDrainEntry(it, amount, odds.chance, odds.outOf) })

fun statDrainPercent(vararg stats: String, percent: Int): Effect =
    Effect.StatDrain(stats.map { StatDrainEntry(it, amount = 0, percent = percent) })

fun statDrain(vararg stats: String, amount: Int, odds: Odds): Effect =
    Effect.StatDrain(stats.map { StatDrainEntry(it, amount, odds.chance, odds.outOf) })

fun telegraph(spotanim: String, windup: Int): TelegraphSpec = TelegraphSpec(spotanim, windup)

fun spawnTile(dx: Int = 0, dz: Int = 0): TargetExpr.Single = TargetExpr.SpawnTile(dx, dz)

fun teleport(to: TargetExpr.Single): Effect = Effect.Teleport(to)

fun walkTo(to: TargetExpr.Single, onArrival: Effect = Effect.NoOp): Effect = Effect.WalkTo(to, onArrival)

fun faceTarget(): Effect = Effect.FaceTarget

fun faceTile(at: TargetExpr.Single, instant: Boolean = false): Effect = Effect.FaceTile(at, instant)

fun transparency(startCycle: Int, endCycle: Int, from: Int, to: Int): Effect =
    Effect.Transparency(startCycle, endCycle, from, to)

fun randomWalkableTile(radius: Int, of: TargetExpr.Single = TargetExpr.Self): TargetExpr =
    TargetExpr.RandomWalkableTile(radius, of)

fun weightedRandom(block: WeightedRandomBuilder.() -> Unit): Selector.WeightedRandom =
    WeightedRandomBuilder().apply(block).build()

@BossDsl
class WeightedRandomBuilder internal constructor() {
    private val entries = mutableListOf<WeightedRef>()

    @BossDsl
    inner class RandomPending(
        private val abilityName: String,
        private val weight: Int,
        private val requires: Condition,
        private val cooldown: Int,
        private val persistCooldown: Boolean,
    ) {
        operator fun unaryPlus() {
            this@WeightedRandomBuilder.entries +=
                WeightedRef(
                    ability = abilityName,
                    weight = weight,
                    cooldown = cooldown,
                    persistCooldown = persistCooldown,
                    requires = requires,
                )
        }
    }

    fun random(
        ability: AbilityRef,
        weight: Int,
        requires: Condition = Condition.Always,
        cooldown: Int = 0,
        persistCooldown: Boolean = false,
    ): RandomPending = RandomPending(ability.name, weight, requires, cooldown, persistCooldown)

    fun random(
        ability: String,
        weight: Int,
        requires: Condition = Condition.Always,
        cooldown: Int = 0,
        persistCooldown: Boolean = false,
    ): RandomPending = RandomPending(ability, weight, requires, cooldown, persistCooldown)

    internal fun build(): Selector.WeightedRandom = Selector.WeightedRandom(entries)
}

fun rotation(block: RotationBuilder.() -> Unit): Selector.Rotation = RotationBuilder().apply(block).build()

@BossDsl
class RotationBuilder internal constructor() {
    private val sequence = mutableListOf<String>()

    @BossDsl
    inner class ThenPending(private val abilityName: String) {
        operator fun unaryPlus() {
            this@RotationBuilder.sequence += abilityName
        }
    }

    fun then(ability: AbilityRef): ThenPending = ThenPending(ability.name)

    fun then(ability: String): ThenPending = ThenPending(ability)

    internal fun build(): Selector.Rotation = Selector.Rotation(sequence)
}

// Re-exports for clean spec authoring
typealias Roll = DamageExpr.Roll
typealias Accuracy = DamageExpr.Accuracy
typealias Fixed = DamageExpr.Fixed
typealias NpcMaxHit = DamageExpr.NpcMaxHit
typealias HpBelow = Condition.HpBelow
typealias TargetPraying = Condition.TargetPraying
typealias InPhase = Condition.InPhase
typealias WeightedRandom = Selector.WeightedRandom
typealias AbilityRef = org.rsmod.api.bosses.spec.AbilityRef
typealias PhaseRef = org.rsmod.api.bosses.spec.PhaseRef
typealias Rotation = Selector.Rotation
typealias Run = Effect.Run
typealias TransitionTo = Effect.TransitionTo
typealias AllInRadius = TargetExpr.AllInRadius
typealias FacingQuadrant = TargetExpr.FacingQuadrant
typealias MeleeAttackType = EngineMeleeAttackType

val Always: Condition = Condition.Always
val WithinMeleeRange: Condition = Condition.WithinMeleeRange
val CurrentTarget: TargetExpr.Single = TargetExpr.CurrentTarget
val CurrentTargetTile: TargetExpr.Single = TargetExpr.CurrentTargetTile
val Self: TargetExpr.Single = TargetExpr.Self
val Centre: TargetExpr.Single = TargetExpr.Centre
val ImpactTile: TargetExpr.Single = TargetExpr.ImpactTile
val CurrentTile: TargetExpr.Single = TargetExpr.CurrentTile
val Melee: HitType = HitType.Melee
val Ranged: HitType = HitType.Ranged
val Magic: HitType = HitType.Magic
val Dragonfire: HitType = HitType.Dragonfire
val DragonfireMetal: HitType = HitType.DragonfireMetal
val DragonfireElvarg: HitType = HitType.DragonfireElvarg
val WyvernIce: HitType = HitType.WyvernIce
val Typeless: HitType = HitType.Typeless
val MagicalRanged: AccuracyKind = AccuracyKind.MagicalRanged
val MagicAccuracy: AccuracyKind = AccuracyKind.Magic

fun setHp(current: VarExpr, base: VarExpr? = null): Effect = Effect.SetHp(current, base)

fun damageSelf(amount: VarExpr): Effect = Effect.DamageSelf(amount)

val Hp: VarExpr = VarExpr.Hp

val BaseHp: VarExpr = VarExpr.BaseHp

operator fun VarExpr.minus(other: VarExpr): VarExpr = VarExpr.Minus(this, other)

fun randomPlayer(area: Area): TargetExpr.Single = TargetExpr.RandomPlayer(area)

val Focus: TargetExpr.Single = TargetExpr.Focus

fun setFocus(who: TargetExpr.Single): Effect = Effect.SetFocus(who)

fun clearFocus(): Effect = Effect.ClearFocus

fun messageParty(area: Area, self: String, others: String): Effect =
    Effect.MessageParty(area, self, others)

fun song(midi: String, area: Area): Effect = Effect.Song(midi, area)

fun exactMove(to: TargetExpr.Single, baseCycles: Int, perTile: Int = 0, teleport: Boolean = false): Effect =
    Effect.ExactMove(to, baseCycles, perTile, teleport)

fun replaceLoc(at: TargetExpr.Single, loc: String): Effect = Effect.ReplaceLoc(at, loc)

fun tagTile(at: TargetExpr.Single, tag: String): Effect = Effect.TagTile(at, tag)

fun untagTile(at: TargetExpr.Single, tag: String): Effect = Effect.UntagTile(at, tag)

fun ownedLocs(loc: String): TileSet = TileSet.OwnedLocs(loc)

fun taggedTiles(tag: String): TileSet = TileSet.Tagged(tag)

fun asNpc(who: NpcExpr, effect: Effect): Effect = Effect.AsNpc(who, effect)

fun ownedNpcs(npcType: String? = null): NpcExpr = NpcExpr.Owned(npcType)

fun nearestOwned(npcType: String, of: TargetExpr.Single, radius: Int): NpcExpr =
    NpcExpr.NearestOwned(npcType, of, radius)

fun customNpcs(select: (boss: Npc, target: Player, owned: List<Npc>) -> List<Npc>): NpcExpr =
    NpcExpr.Custom(select)

fun despawnSelf(): Effect = Effect.DespawnSelf

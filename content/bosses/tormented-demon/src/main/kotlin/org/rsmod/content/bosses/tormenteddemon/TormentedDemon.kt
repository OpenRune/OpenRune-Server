package org.rsmod.content.bosses.tormenteddemon

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ImpactRounding
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.DemonbaneChecks
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.types.AttackType
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.hit.FULL_STYLE_PROTECTION
import org.rsmod.api.npc.hit.styleReduction
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isOutOfCombat
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.setActiveMoveSpeed
import org.rsmod.api.player.vars.varMoveSpeed
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.interact.InteractionPlayer
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * A fight runs in cycles of 60 ticks. Each cycle starts with a burst of flames that drops the
 * demon's fire shield until it has been attacked once, and leaves the demon defenceless from tick
 * 30 on. The first burst answers the player's first attack; every later one comes with fire bombs,
 * which all demons on the same player throw together.
 */
class TormentedDemon
@Inject
constructor(
    deps: BossDeps,
    private val routeFactory: RouteFactory,
    private val rayCast: RayCastValidator,
    private val interactions: AiPlayerInteractions,
    private val attackTypes: AttackTypes,
) : BossPluginScript(deps) {
    private val defencelessModels: Map<Int, Int> by lazy {
        mapOf(
            "npc.tormented_demon_1".asRSCM(RSCMType.NPC) to DEFENCELESS_MODEL_1,
            "npc.tormented_demon_2".asRSCM(RSCMType.NPC) to DEFENCELESS_MODEL_2,
        )
    }

    private val abyssalWeapons: Set<Int> by lazy {
        ABYSSAL_WEAPONS.map { it.asRSCM(RSCMType.OBJ) }.toSet()
    }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps, onModifyHit = { onDemonHit(npc, hit) })

        for (type in spec.npcTypes) {
            onEvent<NpcStateEvents.Spawn>(type.asRSCM(RSCMType.NPC)) { prepare(npc) }
            onAiTimer(type) { tick(npc) }
        }
        onEvent<NpcStateEvents.Respawn> {
            if (npc.id in defencelessModels) {
                prepare(npc)
                showSummon(npc)
            }
        }

        deps.extensionRegistry.register("td.burst") { _, npc, target, _ -> openFight(npc, target) }
        deps.extensionRegistry.register("td.single_bomb") { _, npc, target, _ ->
            throwBomb(npc, target, target.coords)
        }
    }

    override val spec =
        boss("npc.tormented_demon_1", "npc.tormented_demon_2") {
            stats(attackRate = TormentedDemonMechanics.ATTACK_RATE)

            val burst =
                ability("burst") {
                    anim("seq.luc2_undead_demon_explosion_fire")
                    include(external("td.burst"))
                }

            val melee =
                ability("melee") {
                    anim("seq.luc2_undead_demon_melee")
                    spotanim("spotanim.luc2_undead_demon_melee_spot", slot = ATTACK_SPOT_SLOT)
                    hit {
                        damage(Accuracy(Roll(0..MAX_HIT)))
                        type(Melee)
                    }
                }

            val ranged =
                ability(ABILITY_RANGED) {
                    anim("seq.luc2_undead_demon_spare_ribs")
                    spotanim("spotanim.luc2_rib_bone_shard_spotanim", slot = ATTACK_SPOT_SLOT)
                    projectile(
                        spotanim = "spotanim.luc2_rib_bone_shard_projectile",
                        config =
                            ProjectileConfig.fixed(
                                startHeight = 400,
                                endHeight = 120,
                                delay = 60,
                                travel = 58,
                                angle = 10,
                                progress = 200,
                            ),
                        hit = Effect.Hit(damage = Accuracy(Roll(0..MAX_HIT)), type = Ranged),
                        impactRounding = ImpactRounding.Up,
                    )
                }

            val magic =
                ability(ABILITY_MAGIC) {
                    anim("seq.luc2_undead_demon_firey_balls")
                    projectile(
                        spotanim = "spotanim.luc2_undead_demon_fireball_proj",
                        config =
                            ProjectileConfig.fixed(
                                startHeight = 344,
                                endHeight = 120,
                                delay = 30,
                                travel = 88,
                                angle = 0,
                                progress = 160,
                            ),
                        hit =
                            Effect.Hit(
                                damage = Accuracy(Roll(0..MAX_HIT)),
                                type = Magic,
                                spotanim = "spotanim.luc2_undead_demon_fireball_impact",
                                spotanimHeight = 124,
                                spotanimOnAccuracy = true,
                            ),
                        impactRounding = ImpactRounding.Up,
                    )
                }

            val singleBomb =
                ability("single_bomb") {
                    anim("seq.luc2_undead_demon_explosion_fire")
                    include(external("td.single_bomb"))
                }

            phase(PHASE_IDLE) { weightedSelectorRandom { +random(burst, weight = 1) } }
            phase(DemonStyle.Melee.phase) {
                weightedSelectorRandom { +random(melee, weight = 1) }
            }
            phase(DemonStyle.Ranged.phase) {
                weightedSelectorRandom { +random(ranged, weight = 1) }
            }
            phase(DemonStyle.Magic.phase) {
                weightedSelectorRandom { +random(magic, weight = 1) }
            }
            phase(DemonStyle.Bombs.phase) {
                weightedSelectorRandom { +random(singleBomb, weight = 1) }
            }
        }

    private fun prepare(npc: Npc) {
        npc.vars[SHIELD_UP] = 1
        npc.vars[SHIELD_STATE] = ShieldState.Up.ordinal
        npc.vars[DEFENCELESS] = 0
        npc.vars[DAMAGE_SINCE_SWAP] = 0
        npc.vars[BURST_AT] = 0
        npc.vars[STUCK_TICKS] = 0
        npc.apRangeOverride = DISTANCE_AP_RANGE
        npc.resetBodyModel()
        pray(npc, PRAYED_STYLES[deps.random.of(PRAYED_STYLES.size)])
        updateDefences(npc)
        npc.aiTimer(1)
    }

    private fun showSummon(npc: Npc) {
        npc.anim("seq.luc2_undead_demon_summon")
        npc.spotanim("spotanim.wgs_undead_demon_summon_spotanim", slot = SHIELD_SPOT_SLOT)
        for ((synth, delay) in SUMMON_SOUNDS) {
            deps.worldRepo.soundArea(npc, synth, delay = delay, radius = SUMMON_SOUND_RADIUS)
        }
    }

    private fun tick(npc: Npc) {
        if (npc.hitpoints <= 0) {
            npc.clearHeadIcon(HEADICON_SLOT)
            npc.spotanim("spotanim.luc2_undead_demon_death_spot")
            npc.aiTimer(TIMER_OFF)
            return
        }
        advanceShield(npc)
        updateDefences(npc)

        val encounter = deps.encounter(npc)
        val style = npc.style()
        val target = npc.target()
        if (target == null) {
            val fought = style != null || npc.hitpoints < npc.baseHitpointsLvl
            if (fought && npc.isOutOfCombat()) endFight(npc, encounter)
            return
        }
        if (style == null) return

        val now = deps.mapClock.cycle
        if (npc.vars[DEFENCELESS] != DEFENCELESS_NOW && now >= npc.vars[BURST_AT] + EXPOSED_AFTER) {
            expose(npc)
        }
        val pack = packOn(target)
        if (npc in pack && pack.all { now >= it.vars[BURST_AT] + CYCLE_TICKS }) {
            shareBombs(pack, target)
        } else if (style == DemonStyle.Melee && isStuck(npc, encounter, target)) {
            val ability = if (deps.random.of(2) == 0) ABILITY_RANGED else ABILITY_MAGIC
            deps.runAbility(npc, target, ability)
            encounter.lastAbilityTick = now
            encounter.nextAttackTick = null
        }
    }

    private fun endFight(npc: Npc, encounter: BossEncounter) {
        encounter.transitionTo(PHASE_IDLE, deps.mapClock.cycle)
        encounter.nextAttackTick = null
        npc.hitpoints = npc.baseHitpointsLvl
        npc.vars[DAMAGE_SINCE_SWAP] = 0
        npc.apRangeOverride = DISTANCE_AP_RANGE
        recoverOnNextHit(npc)
    }

    private fun openFight(npc: Npc, target: Player) {
        val others = packOn(target).filter { it !== npc }.mapNotNull { it.style() }
        startCycle(npc)
        fightWith(npc, target, DemonRoles.join(others, deps.random))
        if (npc.style() == DemonStyle.Bombs) throwBomb(npc, target, target.coords)
    }

    private fun startCycle(npc: Npc) {
        npc.vars[BURST_AT] = deps.mapClock.cycle
        npc.spotanim("spotanim.luc2_undead_demon_explosion_fire_spot", slot = SHIELD_SPOT_SLOT)
        if (npc.shield != ShieldState.Down) npc.shield = ShieldState.Dropping
        recoverOnNextHit(npc)
    }

    private fun fightWith(npc: Npc, target: Player, style: DemonStyle) {
        val now = deps.mapClock.cycle
        val previous = npc.style()
        val encounter = deps.encounter(npc)
        encounter.transitionTo(style.phase, now)
        encounter.lastAbilityTick = now
        encounter.nextAttackTick = null
        npc.apRangeOverride = if (style == DemonStyle.Melee) null else DISTANCE_AP_RANGE

        val stepsBack = previous == DemonStyle.Melee && npc.isWithinDistance(target, 1)
        if (stepsBack && style.isDistance) {
            val uid = target.uid
            npc.walkTo(routeFactory, retreatTile(npc, target)) {
                uid.resolve(deps.playerList)?.let { engage(npc, it) }
            }
        } else {
            engage(npc, target)
        }
    }

    private fun engage(npc: Npc, target: Player) {
        if (npc.hitpoints <= 0 || !target.isValidTarget()) return
        if (npc.style() == DemonStyle.Melee) {
            npc.opPlayer2(target, interactions)
        } else {
            npc.apPlayer2(target, interactions)
        }
    }

    private fun shareBombs(pack: List<Npc>, target: Player) {
        bind(pack.first(), target)
        val tiles = listOf(target.coords) + walkableNeighbours(target.coords)
        for ((index, npc) in pack.withIndex()) {
            npc.anim("seq.luc2_undead_demon_explosion_fire")
            for (tile in tiles.drop(index * BOMBS_PER_DEMON).take(BOMBS_PER_DEMON)) {
                throwBomb(npc, target, tile)
            }
            startCycle(npc)
        }
        val next = pack.map { DemonRoles.next(it.style()!!, pack.size, deps.random) }
        for ((npc, style) in pack.zip(next)) fightWith(npc, target, style)
    }

    private fun bind(npc: Npc, target: Player) {
        npc.spotanim("spotanim.entangle_casting", height = 240, slot = ATTACK_SPOT_SLOT)
        target.spotanim("spotanim.entangle_impact", height = 124)
        target.mes("The demon's spell binds you!")
        CombatEffects.freeze(target, BIND_TICKS, force = true, notify = false)
        if (target.varMoveSpeed != MoveSpeed.Run) return
        target.setActiveMoveSpeed(MoveSpeed.Walk)
        val uid = target.uid
        deps.worldQueues.add(RUN_DISABLED_TICKS) {
            uid.resolve(deps.playerList)?.setActiveMoveSpeed(MoveSpeed.Run)
        }
    }

    private fun throwBomb(npc: Npc, target: Player, tile: CoordGrid) {
        val shadow = SpotanimType(BOMB_SHADOW.asRSCM(RSCMType.SPOTANIM))
        val impact = SpotanimType(BOMB_IMPACT.asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.spotanimMap(shadow, tile, delay = BOMB_SHADOW_DELAY)
        deps.worldRepo.spotanimMap(impact, tile, delay = BOMB_FLIGHT_START + BOMB_FLIGHT)
        deps.bossProjectile(
            spotanim = BOMB_PROJECTILE.asRSCM(RSCMType.SPOTANIM),
            src = npc.coords.translate(1, 1),
            target = tile,
            startHeight = 344,
            endHeight = 0,
            delay = BOMB_FLIGHT_START,
            travel = BOMB_FLIGHT,
            curve = 30,
            progress = 128,
        )
        val uid = target.uid
        deps.worldQueues.add(BOMB_LAND_TICKS) {
            val player = uid.resolve(deps.playerList) ?: return@add
            if (player.coords != tile || !player.isValidTarget()) return@add
            val damage = deps.random.of(BOMB_MIN_DAMAGE, BOMB_MAX_DAMAGE)
            player.finishNpcHit(npc, 1, HitType.Typeless, damage, deps.playerHitModifier)
        }
    }

    private fun walkableNeighbours(center: CoordGrid): List<CoordGrid> {
        val tiles =
            NEIGHBOURS.map { (dx, dz) -> center.translate(dx, dz) }.filter(::isWalkable)
                .toMutableList()
        for (i in tiles.indices.reversed()) {
            val j = deps.random.of(i + 1)
            tiles[i] = tiles.set(j, tiles[i])
        }
        return tiles
    }

    private fun isWalkable(coord: CoordGrid): Boolean {
        val flags = deps.collision[coord.x, coord.z, coord.level]
        return flags and (CollisionFlag.BLOCK_WALK or CollisionFlag.LOC) == 0
    }

    private fun retreatTile(npc: Npc, target: Player): CoordGrid {
        val dx = awayFrom(npc.coords.x + 1 - target.coords.x)
        val dz = awayFrom(npc.coords.z + 1 - target.coords.z)
        return npc.coords.translate(dx * RETREAT_DISTANCE, dz * RETREAT_DISTANCE)
    }

    private fun awayFrom(delta: Int): Int =
        when {
            delta > 0 -> 1
            delta < 0 -> -1
            else -> if (deps.random.of(2) == 0) -1 else 1
        }

    /** A demon that wants to melee but has no way to the player attacks from where it stands. */
    private fun isStuck(npc: Npc, encounter: BossEncounter, target: Player): Boolean {
        if (npc.isWithinDistance(target, 1) || npc.hasMovedPreviousCycle) {
            npc.vars[STUCK_TICKS] = 0
            return false
        }
        val stuckFor = ++npc.vars[STUCK_TICKS]
        val rate = TormentedDemonMechanics.ATTACK_RATE
        val readyAt = encounter.nextAttackTick ?: (encounter.lastAbilityTick + rate)
        return stuckFor >= MIN_STUCK_TICKS &&
            deps.mapClock.cycle >= readyAt &&
            npc.isWithinDistance(target, DISTANCE_AP_RANGE) &&
            rayCast.hasLineOfSight(
                source = npc.coords,
                destination = target.coords,
                srcWidth = npc.size,
                srcLength = npc.size,
            )
    }

    private fun onDemonHit(npc: Npc, hit: HitBuilder) {
        if (!hit.isFromPlayer || hit.type == HitType.Typeless) return
        val attacker = hit.sourceUid?.let { PlayerUid(it).resolve(deps.playerList) } ?: return
        if (npc.target() == null) fightBack(npc, attacker)
        if (npc.vars[DEFENCELESS] == DEFENCELESS_UNTIL_HIT) {
            npc.vars[DEFENCELESS] = 0
            npc.resetBodyModel()
        }
        when (npc.shield) {
            ShieldState.Down,
            ShieldState.Struck -> strikeUnshielded(npc, attacker, hit)
            ShieldState.Rising -> {
                npc.spotanim("spotanim.luc2_undead_demon_shield_restore_spot", slot = SHIELD_SPOT_SLOT)
                npc.shield = ShieldState.Risen
                absorb(hit)
            }
            ShieldState.Risen -> absorb(hit)
            ShieldState.Up,
            ShieldState.Dropping -> {
                npc.spotanim("spotanim.luc2_undead_demon_shield_spot", slot = SHIELD_SPOT_SLOT)
                absorb(hit)
            }
        }
        if (npc.styleReduction(hit.type, hit.penetration) < FULL_STYLE_PROTECTION) {
            npc.vars[DAMAGE_SINCE_SWAP] += hit.damage
        }
        if (TormentedDemonMechanics.shouldSwapPrayer(npc.vars[DAMAGE_SINCE_SWAP])) {
            npc.vars[DAMAGE_SINCE_SWAP] = 0
            pray(npc, hit.type)
            deps.encounter(npc).nextAttackTick = deps.mapClock.cycle + PRAYER_STALL_TICKS
        }
    }

    private fun absorb(hit: HitBuilder) {
        val weapon = hit.righthandType()
        val piercing =
            DemonbaneChecks.isDemonbane(hit.type, weapon, hit.secondaryType()) ||
                hit.type == HitType.Melee && weapon != null && weapon.id in abyssalWeapons
        if (!piercing) hit.damage = TormentedDemonMechanics.shielded(hit.damage)
    }

    /** The burst answers the attack itself, a tick later, not its hit landing. */
    private fun fightBack(npc: Npc, attacker: Player) {
        val uid = attacker.uid
        deps.worldQueues.add(1) {
            val player = uid.resolve(deps.playerList) ?: return@add
            if (npc.isSlotAssigned && npc.target() == null) engage(npc, player)
        }
    }

    private fun strikeUnshielded(npc: Npc, player: Player, hit: HitBuilder) {
        npc.shield = ShieldState.Struck
        if (!isPunishing(player, hit)) return
        val now = deps.mapClock.cycle
        val speed = player.actionDelay - now
        if (npc.styleReduction(hit.type, hit.penetration) >= FULL_STYLE_PROTECTION) {
            hit.damage = TormentedDemonMechanics.punishThroughPrayer(speed)
            hit.penetration = FULL_STYLE_PROTECTION
        }
        val delay = TormentedDemonMechanics.punishDelay(packOn(player).size)
        if (delay < speed) player.actionDelay = now + delay
    }

    private fun isPunishing(player: Player, hit: HitBuilder): Boolean =
        when (hit.type) {
            HitType.Melee -> attackTypes.get(player) == AttackType.Crush
            HitType.Ranged -> attackTypes.get(player) == AttackType.Heavy
            HitType.Magic -> hit.secondaryType() != null
            HitType.Typeless -> false
        }

    private fun advanceShield(npc: Npc) {
        when (npc.shield) {
            ShieldState.Dropping ->
                if (deps.mapClock.cycle >= npc.vars[BURST_AT] + SHIELD_DROP_TICKS) {
                    npc.shield = ShieldState.Down
                }
            ShieldState.Struck -> npc.shield = ShieldState.Rising
            ShieldState.Risen -> npc.shield = ShieldState.Up
            ShieldState.Up,
            ShieldState.Down,
            ShieldState.Rising -> {}
        }
    }

    private fun updateDefences(npc: Npc) {
        val shieldDown = npc.shield == ShieldState.Down
        npc.vars[SHIELD_UP] = if (shieldDown) 0 else 1
        npc.vars["varn.guaranteed_hit"] = if (shieldDown || npc.vars[DEFENCELESS] != 0) 1 else 0
        val prayed = npc.vars[PRAYED_STYLE]
        npc.vars["varn.protect_melee"] = if (prayed == 1) FULL_STYLE_PROTECTION else 0
        npc.vars["varn.protect_ranged"] = if (prayed == 2) FULL_STYLE_PROTECTION else 0
        npc.vars["varn.protect_magic"] = if (prayed == 3) FULL_STYLE_PROTECTION else 0
    }

    private fun expose(npc: Npc) {
        npc.vars[DEFENCELESS] = DEFENCELESS_NOW
        npc.spotanim("spotanim.luc2_undead_accuracy_debuff", slot = DEFENCELESS_SPOT_SLOT)
        defencelessModels[npc.id]?.let(npc::setBodyModel)
        updateDefences(npc)
    }

    private fun recoverOnNextHit(npc: Npc) {
        if (npc.vars[DEFENCELESS] != 0) npc.vars[DEFENCELESS] = DEFENCELESS_UNTIL_HIT
    }

    /** Shows the new prayer at once; it only protects from the next tick on, in [updateDefences]. */
    private fun pray(npc: Npc, style: HitType) {
        val index = PRAYED_STYLES.indexOf(style)
        npc.vars[PRAYED_STYLE] = index + 1
        npc.setHeadIcon(HEADICON_SLOT, HEADICON_GRAPHIC, index)
    }

    private fun packOn(target: Player): List<Npc> =
        deps.npcRepo
            .findAll(ZoneKey.from(target.coords), PACK_ZONE_RADIUS)
            .filter { it.id in defencelessModels && it.hitpoints > 0 }
            .filter { it.style() != null && it.target()?.uid == target.uid }
            .toList()

    private fun Npc.target(): Player? =
        (interaction as? InteractionPlayer)?.uid?.resolve(deps.playerList)

    private fun Npc.style(): DemonStyle? =
        DemonStyle.ofPhase(deps.encounter(this).currentPhaseName)

    private var Npc.shield: ShieldState
        get() = ShieldState.entries[vars[SHIELD_STATE]]
        set(value) {
            vars[SHIELD_STATE] = value.ordinal
        }

    /** [Struck] and [Risen] last for the rest of the tick, so every hit of one attack counts alike. */
    private enum class ShieldState {
        Up,
        Dropping,
        Down,
        Struck,
        Rising,
        Risen,
    }

    private companion object {
        private const val SHIELD_UP = "varn.td_shield_up"
        private const val SHIELD_STATE = "varn.td_shield_state"
        private const val PRAYED_STYLE = "varn.td_overhead_style"
        private const val DAMAGE_SINCE_SWAP = "varn.td_damage_since_swap"
        private const val DEFENCELESS = "varn.td_defenceless"
        private const val BURST_AT = "varn.td_burst_at"
        private const val STUCK_TICKS = "varn.td_stuck_ticks"

        private const val DEFENCELESS_NOW = 1
        private const val DEFENCELESS_UNTIL_HIT = 2

        private const val PHASE_IDLE = "idle"
        private const val ABILITY_RANGED = "ranged"
        private const val ABILITY_MAGIC = "magic"

        private const val TIMER_OFF = -1
        private const val CYCLE_TICKS = 60
        private const val EXPOSED_AFTER = 30
        private const val SHIELD_DROP_TICKS = 2
        private const val PRAYER_STALL_TICKS = 5

        private const val DISTANCE_AP_RANGE = 10
        private const val MIN_STUCK_TICKS = 3
        private const val RETREAT_DISTANCE = 3
        private const val PACK_ZONE_RADIUS = 3

        private const val DEFENCELESS_MODEL_1 = 55475
        private const val DEFENCELESS_MODEL_2 = 55474

        private const val HEADICON_SLOT = 0
        private const val HEADICON_GRAPHIC = 440
        private val PRAYED_STYLES = listOf(HitType.Melee, HitType.Ranged, HitType.Magic)

        private const val ATTACK_SPOT_SLOT = 2
        private const val SHIELD_SPOT_SLOT = 4
        private const val DEFENCELESS_SPOT_SLOT = 5

        private const val MAX_HIT = 31

        private const val BIND_TICKS = 3
        private const val RUN_DISABLED_TICKS = 5
        private const val BOMBS_PER_DEMON = 2
        private const val BOMB_LAND_TICKS = 4
        private const val BOMB_FLIGHT_START = 45
        private const val BOMB_FLIGHT = 70
        private const val BOMB_SHADOW_DELAY = 30

        // UNVERIFIED: recordings show hits from 23 to 40, the wiki gives 45 as the highest.
        private const val BOMB_MIN_DAMAGE = 20
        private const val BOMB_MAX_DAMAGE = 45

        private const val BOMB_PROJECTILE = "spotanim.luc2_undead_demon_fireball_large_proj"
        private const val BOMB_IMPACT = "spotanim.luc2_undead_demon_fireball_large_impact"
        private const val BOMB_SHADOW = "spotanim.gargboss_debris_shadow_90"

        private const val SUMMON_SOUND_RADIUS = 7
        private val SUMMON_SOUNDS =
            listOf(
                "synth.wgs_td_fire_shield_restore_floor_burn_longer_02" to 4,
                "synth.wgs_td_fire_shield_restore_03" to 128,
                "synth.wgs_td_demon_explosion_charge_no_flames_02" to 136,
            )

        private val ABYSSAL_WEAPONS =
            listOf(
                "obj.abyssal_whip",
                "obj.abyssal_whip_lava",
                "obj.abyssal_whip_ice",
                "obj.league_3_whip",
                "obj.abyssal_tentacle",
                "obj.league_3_whip_tentacle",
                "obj.abyssal_bludgeon",
                "obj.abyssal_dagger",
                "obj.abyssal_dagger_p",
                "obj.abyssal_dagger_p+",
                "obj.abyssal_dagger_p++",
                "obj.bh_abyssal_dagger_imbue",
                "obj.bh_abyssal_dagger_p_imbue",
                "obj.bh_abyssal_dagger_p+_imbue",
                "obj.bh_abyssal_dagger_p++_imbue",
            )

        private val NEIGHBOURS =
            listOf(-1 to -1, 0 to -1, 1 to -1, -1 to 0, 1 to 0, -1 to 1, 0 to 1, 1 to 1)
    }
}

internal object TormentedDemonMechanics {
    const val ATTACK_RATE: Int = 6
    const val PRAYER_SWAP_DAMAGE: Int = 150
    private const val PUNISH_DELAY = 4

    fun shouldSwapPrayer(damageSinceSwap: Int): Boolean = damageSinceSwap >= PRAYER_SWAP_DAMAGE

    fun shielded(damage: Int): Int = damage * 4 / 5

    fun punishThroughPrayer(speed: Int): Int =
        ((speed * speed - PUNISH_DELAY * PUNISH_DELAY) / 3).coerceAtLeast(0)

    fun punishDelay(demons: Int): Int = (PUNISH_DELAY - (demons - 1).coerceAtLeast(0)).coerceAtLeast(1)
}

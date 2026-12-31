package org.rsmod.content.bosses.dukesucellus

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.player.events.PlayerHitEvents
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenFullOverlay
import org.rsmod.api.player.ui.ifSetAnim
import org.rsmod.api.script.onEvent
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType as EngineHitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class DukeSucellus
@Inject
constructor(
    deps: BossDeps,
    private val eventBus: EventBus,
    private val npcList: NpcList,
    private val awakenedAttacks: DukeSucellusAwakened,
) : BossPluginScript(deps) {

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onHit = {
                if (hit.damage > 0) {
                    val centre = npc.coords.translate(HIT_SYNTH_OFFSET, HIT_SYNTH_OFFSET)
                    deps.worldRepo.soundArea(centre, HIT_SYNTH, radius = HIT_SYNTH_RADIUS)
                }
            },
        )
        awakenedAttacks.registerExtensions()

        deps.extensionRegistry.register(MELEE_ICICLES) { _, npc, _, _ -> spawnIcicles(npc) }
        deps.extensionRegistry.register(MELEE_SLAM) { _, npc, _, _ -> slam(npc) }
        deps.extensionRegistry.register(GAZE_START) { _, npc, target, _ ->
            npc.vars[AFTER_GAZE_VARN] = 1
            if (target.isValidTarget()) openGaze(npc, target)
        }
        deps.extensionRegistry.register(STANDARD_ATTACK) { _, npc, _, _ ->
            npc.vars[FLARE_ATTACKS_VARN] = npc.vars[FLARE_ATTACKS_VARN] + 1
            npc.vars[AFTER_GAZE_VARN] = 0
        }
        deps.extensionRegistry.register(GAS_FLARE_CAST) { _, npc, target, _ ->
            fireGasFlare(npc, target)
        }
        deps.extensionRegistry.register(GAS_FLARE_REPEAT_CAST) { _, npc, target, _ ->
            castGasFlare(npc, target)
        }
        deps.extensionRegistry.register(MAGIC_LANDED) { _, npc, _, _ -> npc.spoilPerfectKill() }
        deps.extensionRegistry.register(ENRAGE) { _, npc, _, _ ->
            deps.encounter(npc).attackRateOverride = ENRAGE_ATTACK_RATE
        }
        onEvent<PlayerHitEvents.Modify> { applyWardOfArceuus(player, hit) }
        deps.extensionRegistry.register(GAZE_RESOLVE) { _, npc, target, _ ->
            if (npc.isFightingDuke() && target.isValidTarget()) resolveGaze(npc, target)
        } }

    private val bossNpcIds: Set<Int> by lazy {
        listOf(BOSS_NPC, SLEEP_NPC).map { it.asRSCM(RSCMType.NPC) }.toSet()
    }

    private fun Player.hasWardOfArceuus(): Boolean = vars[WARD_OF_ARCEUUS_VARBIT] == 1

    private fun applyWardOfArceuus(player: Player, hit: HitBuilder) {
        if (!hit.isFromNpc || !player.hasWardOfArceuus()) return
        val source = hit.sourceUid?.let { NpcUid(it).resolve(npcList) } ?: return
        if (source.type.id !in bossNpcIds) return
        hit.damage -= hit.damage / 10
    }

    private fun behindPillar(npc: Npc, target: Player): Boolean {
        val west = npc.coords.x
        val east = west + npc.size - 1
        return target.coords.x in (west - 2)..(west - 1) || target.coords.x in (east + 1)..(east + 2)
    }

    private fun glowComponent(): Int = GLOW_COMPONENT.asRSCM(RSCMType.COMPONENT)

    private fun seq(name: String) = ServerCacheManager.getAnim(name)

    private fun openGaze(npc: Npc, target: Player) {
        npc.setBodyModels(listOf(DUKE_BODY_MODEL, DUKE_OPEN_EYE_MODEL))
        target.runClientScript(SCREEN_GLOW_START_SCRIPT, GAZE_GLOW_COLOUR, glowComponent(), 0, 120, 255, 150)
        target.ifOpenFullOverlay(GAZE_INTERFACE, eventBus)
        target.ifSetAnim(GAZE_EYE_COMPONENT, seq(GAZE_EYE_APPEAR_SEQ))
        target.soundSynth(GAZE_CHARGE_SYNTH)
        deps.worldQueues.add(GAZE_RESOLVE_DELAY + GAZE_CLOSE_DELAY) {
            if (npc.isSlotAssigned) npc.setBodyModels(listOf(DUKE_BODY_MODEL, -1))
            target.ifCloseOverlay(GAZE_INTERFACE, eventBus)
        }
    }

    private fun resolveGaze(npc: Npc, target: Player) {
        target.runClientScript(SCREEN_GLOW_END_SCRIPT, GAZE_GLOW_COLOUR, glowComponent(), 0, 30, 255)
        target.ifSetAnim(GAZE_EYE_COMPONENT, seq(GAZE_EYE_DISAPPEAR_SEQ))
        target.soundSynth(GAZE_RESOLVE_SYNTH)
        if (behindPillar(npc, target)) {
            target.spam(GAZE_AVOID_MESSAGE)
            return
        }
        target.spam(GAZE_FAIL_MESSAGE)
        target.spotanim(GAZE_FREEZE_SPOTANIM, slot = GAZE_FREEZE_SPOTANIM_SLOT)
        target.frozen = true
        target.routeDestination.clear()
        target.timer("timer.combat_freeze", GAZE_FREEZE_TICKS)
        deps.worldQueues.add(1) { if (target.isValidTarget()) target.mes(GAZE_FROZEN_MESSAGE) }
        npc.spoilPerfectKill()
        val damage = deps.random.of(if (npc.isAwakenedDuke()) GAZE_DAMAGE_AWAKENED else GAZE_DAMAGE)
        target.finishNpcHit(npc, GAZE_HIT_DELAY, EngineHitType.Typeless, damage, deps.playerHitModifier)
    }

    private fun ventCentres(npc: Npc): List<CoordGrid> =
        VENT_OFFSETS.map { (dx, dy) -> npc.coords.translate(dx, dy) }

    private fun nearestFreeVent(npc: Npc, target: Player): CoordGrid {
        val nearest = ventCentres(npc).sortedBy { it.chebyshevDistance(target.coords) }
        return nearest.firstOrNull { !isBurning(it) } ?: nearest.first()
    }

    // A cloud that rose this very tick does not count yet, so two flares may share a vent.
    private fun isBurning(vent: CoordGrid): Boolean =
        deps.npcRepo.findAll(vent.translate(-1, -1)).any {
            it.isType(GAS_VENT_NPC) &&
                it.lifecycleDelCycle - GAS_VENT_DESPAWN_DURATION < deps.mapClock.cycle
        }

    private fun flareThreshold(npc: Npc): Int {
        val stored = npc.vars[FLARE_THRESHOLD_VARN]
        return if (stored > 0) stored else FIRST_FLARE_ATTACKS
    }

    private fun flareDue(npc: Npc): Boolean =
        npc.vars[AFTER_GAZE_VARN] == 0 && npc.vars[FLARE_ATTACKS_VARN] >= flareThreshold(npc)

    private fun hpFraction(npc: Npc): Double = npc.hitpoints.toDouble() / npc.baseHitpointsLvl.coerceAtLeast(1)

    private fun isEnraged(npc: Npc): Boolean =
        if (npc.isAwakenedDuke()) {
            npc.hitpoints <= AWAKENED_ENRAGE_HITPOINTS
        } else {
            hpFraction(npc) <= ENRAGE_HP_FRACTION
        }

    private fun fireGasFlare(npc: Npc, target: Player) {
        npc.vars[FLARE_ATTACKS_VARN] = 0
        npc.vars[FLARE_THRESHOLD_VARN] =
            when {
                isEnraged(npc) -> FLARE_ATTACKS_LOW_HP
                hpFraction(npc) > FLARE_SLOW_HP -> FLARE_ATTACKS_HIGH_HP
                else -> FLARE_ATTACKS_MID_HP
            }
        castGasFlare(npc, target)
    }

    private fun castGasFlare(npc: Npc, target: Player) {
        val vent = nearestFreeVent(npc, target)
        target.soundSynth(GAS_FLARE_SYNTH)
        deps.bossProjectile(
            spotanim = GAS_FLARE_PROJECTILE.asRSCM(RSCMType.SPOTANIM),
            src = npc.coords.translate(MOUTH_DX, MOUTH_DZ),
            target = vent,
            startHeight = GAS_PROJECTILE_START_HEIGHT,
            endHeight = GAS_PROJECTILE_END_HEIGHT,
            delay = GAS_PROJECTILE_DELAY,
            travel = GAS_PROJECTILE_TRAVEL,
            curve = GAS_PROJECTILE_ANGLE,
            progress = GAS_PROJECTILE_PROGRESS,
        )
        deps.worldQueues.add(GAS_VENT_SPAWN_TICKS) {
            if (npc.isFightingDuke()) spawnGasVent(npc, vent)
        }
    }

    private fun spawnGasVent(npc: Npc, centre: CoordGrid) {
        val ventType = ServerCacheManager.getNpc(GAS_VENT_NPC) ?: return
        val vent = Npc(ventType, centre.translate(-1, -1))
        vent.mode = NpcMode.None
        deps.npcRepo.add(vent, GAS_VENT_DESPAWN_DURATION)
        vent.spotanim(GAS_VENT_SPAWN_SPOTANIM, GAS_VENT_SPAWN_SPOTANIM_DELAY)

        for (tick in GAS_VENT_IDLE_TICKS until GAS_VENT_DESPAWN_TICKS step GAS_VENT_IDLE_INTERVAL) {
            deps.worldQueues.add(tick) {
                if (!vent.isSlotAssigned) return@add
                vent.spotanim(GAS_VENT_IDLE_SPOTANIM)
                deps.worldRepo.soundArea(centre, GAS_VENT_SYNTH, radius = GAS_VENT_SYNTH_RADIUS)
            }
        }
        deps.worldQueues.add(GAS_VENT_DESPAWN_TICKS) {
            if (vent.isSlotAssigned) vent.spotanim(GAS_VENT_DESPAWN_SPOTANIM)
        }
        for (tick in GAS_VENT_IDLE_TICKS..GAS_VENT_DESPAWN_TICKS) {
            deps.worldQueues.add(tick) { if (npc.isFightingDuke()) strikeGas(npc, centre) }
        }
    }

    private fun strikeGas(npc: Npc, centre: CoordGrid) {
        for (player in deps.playerList) {
            if (!player.isValidTarget() || centre.chebyshevDistance(player.coords) > GAS_CLOUD_RADIUS) continue
            val drain =
                if (player.hasWardOfArceuus()) {
                    GAS_PRAYER_DRAIN * WARD_PRAYER_DRAIN_PERCENT / 100
                } else {
                    GAS_PRAYER_DRAIN
                }
            player.statSub("stat.prayer", drain, 0)
            npc.spoilPerfectKill()
            val range = if (npc.isAwakenedDuke()) GAS_DAMAGE_AWAKENED else GAS_DAMAGE
            val damage = deps.random.of(range)
            player.finishNpcHit(npc, GAS_HIT_DELAY, EngineHitType.Typeless, damage, deps.playerHitModifier)
        }
    }

    private fun mapSpot(spot: String, coords: CoordGrid) {
        deps.worldRepo.spotanimMap(SpotanimType(spot.asRSCM(RSCMType.SPOTANIM)), coords)
    }

    private fun tilesInFront(npc: Npc): List<CoordGrid> =
        List(npc.size) { npc.coords.translate(it, -1) }

    private fun spawnIcicles(npc: Npc) {
        val tiles = tilesInFront(npc)
        for ((index, tile) in tiles.withIndex()) {
            val fromEdge = minOf(index, tiles.lastIndex - index)
            val spot = MELEE_ICICLE_SPOTANIMS[fromEdge.coerceAtMost(MELEE_ICICLE_SPOTANIMS.lastIndex)]
            mapSpot(spot, tile)
        }
    }

    private fun slam(npc: Npc) {
        if (!npc.isFightingDuke()) return
        val tiles = tilesInFront(npc).toSet()
        val range = if (npc.isAwakenedDuke()) MELEE_SLAM_DAMAGE_AWAKENED else MELEE_SLAM_DAMAGE
        for (player in deps.playerList) {
            if (!player.isValidTarget() || player.coords !in tiles) continue
            npc.spoilPerfectKill()
            val damage = deps.random.of(range)
            val modifier = deps.playerHitModifier
            player.finishNpcHit(npc, 1, EngineHitType.Melee, damage, modifier, MELEE_SLAM_PENETRATION)
        }
    }

    private fun melee(): Effect =
        sequence(
            external(STANDARD_ATTACK),
            anim(MELEE_SEQ),
            spotanim(MELEE_NPC_SPOTANIM),
            sound(MELEE_SYNTH, radius = MELEE_SYNTH_RADIUS, at = offset(Self, MOUTH_DX, 0)),
            external(MELEE_ICICLES),
            whenever(awakened, meleeChip(MELEE_CHIP_DAMAGE_AWAKENED), meleeChip(MELEE_CHIP_DAMAGE)),
            wait(MELEE_SLAM_DELAY),
            external(MELEE_SLAM),
        )

    private fun meleeChip(damage: IntRange): Effect = hit {
        damage(DamageExpr.Accuracy(damage.roll(), meleeAttackType = MeleeAttackType.Crush))
        type(Melee)
        penetration(MELEE_CHIP_PENETRATION)
    }

    private fun rangedMagic(): Effect =
        sequence(
            external(STANDARD_ATTACK),
            anim(MAGIC_SEQ),
            whenever(awakened, magicBolt(MAGIC_DAMAGE_AWAKENED), magicBolt(MAGIC_DAMAGE)),
        )

    private fun magicBolt(damage: IntRange): Effect =
        projectile(
            spotanim = MAGIC_PROJECTILE_SPOTANIM,
            config = MAGIC_PROJECTILE,
            from = offset(Self, MOUTH_DX, MOUTH_DZ),
            hit = hit {
                damage(DamageExpr.Accuracy(damage.roll()))
                type(Magic)
                penetration(MAGIC_PENETRATION)
                spotanim(MAGIC_IMPACT_SPOTANIM)
                hitSound(MAGIC_IMPACT_SYNTH)
                // Even a splash costs the perfect kill.
                onHit(external(MAGIC_LANDED), evenOnMiss = true)
            },
        )

    private fun gazeSpecial(): Effect =
        sequence(
            anim(GAZE_SEQ),
            message(GAZE_WARNING_MESSAGE),
            external(GAZE_START),
            wait(GAZE_RESOLVE_DELAY),
            external(GAZE_RESOLVE),
            wait(GAZE_CLOSE_DELAY),
        )

    private fun gasFlare(bile: AbilityRef): Effect =
        sequence(
            anim(GAS_FLARE_SEQ),
            external(GAS_FLARE_CAST),
            whenever(
                awakened,
                whenever(Condition.HpBelow(FLARE_BARRAGE_HP), gasBarrage(bile)),
                whenever(
                    Condition.HpBelow(FLARE_ECHO_HP),
                    sequence(repeatedFlare(3), flareRecovery()),
                ),
            ),
        )

    private fun gasBarrage(bile: AbilityRef): Effect =
        sequence(
            repeatedFlare(3),
            repeatedFlare(2),
            repeatedFlare(2),
            flareRecovery(),
            // UNVERIFIED: the odds. Four of the six recorded barrages ended in bile.
            whenever(Condition.HpBelow(BILE_HP) and chance(1, outOf = 2), forceNext(bile)),
        )

    private fun repeatedFlare(gap: Int): Effect =
        sequence(wait(gap), anim(GAS_FLARE_SEQ), external(GAS_FLARE_REPEAT_CAST))

    private fun flareRecovery(): Effect =
        whenever(enraged, nextAttackIn(FLARE_RECOVERY_ENRAGED), nextAttackIn(FLARE_RECOVERY))

    private fun bile(): Effect =
        sequence(anim(GAS_FLARE_SEQ), external(DukeSucellusAwakened.BILE))

    private val awakened: Condition = varnIs("varn.awakened_state", 1)
    private val enraged: Condition = Condition.Custom { npc, _ -> isEnraged(npc) }
    private val flareDueCondition: Condition = Condition.Custom { npc, _ -> flareDue(npc) }

    override val spec: BossSpec by lazy {
        boss(BOSS_NPC, SLEEP_NPC) {
            stats(attackRate = ATTACK_RATE)

            val melee = ability("melee", melee())
            val rangedMagic = ability("ranged_magic", rangedMagic())
            val special = ability("gaze_special", gazeSpecial())
            val bile = ability("bile", bile())
            val gasFlare = ability("gas_flare", gasFlare(bile))

            triggers {
                enraged runs external(ENRAGE)
                (awakened and Condition.HpBelow(ORB_HP)) runs external(DukeSucellusAwakened.ORBS)
            }

            phase("main") {
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(rangedMagic, weight = 1, requires = Condition.Not(WithinMeleeRange))
                }
                forceEveryAttacks(ATTACKS_PER_GAZE, ATTACKS_PER_GAZE, special)
                forceWhen(flareDueCondition, gasFlare)
            }
        }
    }

    private companion object {
        private const val BOSS_NPC = "npc.duke_sucellus_awake"
        private const val SLEEP_NPC = "npc.duke_sucellus_asleep"

        private const val HIT_SYNTH = "synth.dt2_duke_hit_impact_03"
        private const val HIT_SYNTH_RADIUS = 9
        private const val HIT_SYNTH_OFFSET = 3

        private const val MOUTH_DX = 3
        private const val MOUTH_DZ = 1

        private const val ATTACK_RATE = 5
        private const val ENRAGE_ATTACK_RATE = 4
        private const val ENRAGE_HP_FRACTION = 0.25
        private const val AWAKENED_ENRAGE_HITPOINTS = 440
        private const val ENRAGE = "duke_sucellus.enrage"

        private const val ATTACKS_PER_GAZE = 5

        private const val MELEE_SEQ = "seq.npc_duke_sucellus01_attack_melee_01"
        private const val MELEE_SYNTH = "synth.throwingknife"
        private const val MELEE_SYNTH_RADIUS = 10
        private const val MELEE_NPC_SPOTANIM = "spotanim.vfx_duke_sucellus_attack_melee_spotanim_npc_01"
        private val MELEE_ICICLE_SPOTANIMS =
            listOf(
                "spotanim.vfx_duke_sucellus_attack_melee_spotanim_tile_01",
                "spotanim.vfx_duke_sucellus_attack_melee_spotanim_tile_02",
                "spotanim.vfx_duke_sucellus_attack_melee_spotanim_tile_03",
                "spotanim.vfx_duke_sucellus_attack_melee_spotanim_tile_04",
            )
        private const val MELEE_ICICLES = "duke_sucellus.melee_icicles"
        private const val MELEE_SLAM = "duke_sucellus.melee_slam"
        private val MELEE_CHIP_DAMAGE = 0..11

        // UNVERIFIED: the wiki gives 11, as in the normal fight. Special worlds show up to 13.
        private val MELEE_CHIP_DAMAGE_AWAKENED = 0..15
        private const val MELEE_CHIP_PENETRATION = 50
        private const val MELEE_SLAM_DELAY = 2
        private val MELEE_SLAM_DAMAGE = 25..56

        // UNVERIFIED: the lower bound is scaled up from the normal fight.
        private val MELEE_SLAM_DAMAGE_AWAKENED = 36..81
        private const val MELEE_SLAM_PENETRATION = 75

        private const val MAGIC_SEQ = "seq.npc_duke_sucellus01_magic_attack_01"
        private const val MAGIC_PROJECTILE_SPOTANIM = "spotanim.vfx_duke_sucellus_attack_magic_projectile_01"
        private const val MAGIC_IMPACT_SPOTANIM = "spotanim.vfx_duke_sucellus_attack_magic_projectile_impact_01"
        private const val MAGIC_IMPACT_SYNTH = "synth.dt2_duke_magic_impact_03"
        private val MAGIC_PROJECTILE =
            ProjectileConfig.fixed(
                startHeight = 87,
                endHeight = 25,
                delay = 50,
                travel = 70,
                angle = 5,
                progress = 32,
            )
        private val MAGIC_DAMAGE = 22..48
        private val MAGIC_DAMAGE_AWAKENED = 32..71
        private const val MAGIC_PENETRATION = 50
        private const val MAGIC_LANDED = "duke_sucellus.magic_landed"

        private const val GAZE_START = "duke_sucellus.gaze_start"
        private const val GAZE_RESOLVE = "duke_sucellus.gaze_resolve"
        private const val GAZE_SEQ = "seq.npc_duke_sucellus01_sight_attack_01"
        private const val GAZE_WARNING_MESSAGE = "<col=a53fff>Duke Sucellus turns his gaze upon you..."
        private const val GAZE_AVOID_MESSAGE = "<col=229628>You manage to avoid Duke Sucellus' gaze."
        private const val GAZE_FAIL_MESSAGE = "<col=ff3045>You failed to avoid Duke Sucellus' gaze."
        private const val GAZE_FROZEN_MESSAGE = "<col=ef1020>You have been frozen!</col>"
        private const val GAZE_RESOLVE_DELAY = 4
        private const val GAZE_CLOSE_DELAY = 2
        private const val DUKE_BODY_MODEL = 49194
        private const val DUKE_OPEN_EYE_MODEL = 49193
        private const val GAZE_INTERFACE = "interface.duke_sight"
        private const val GAZE_EYE_COMPONENT = "component.duke_sight:duke_eye_model"
        private const val GAZE_EYE_APPEAR_SEQ = "seq.interface_icon_cthonian01_appear"
        private const val GAZE_EYE_DISAPPEAR_SEQ = "seq.interface_icon_cthonian01_disappear"
        private const val SCREEN_GLOW_START_SCRIPT = 3128
        private const val SCREEN_GLOW_END_SCRIPT = 1896
        private const val GLOW_COMPONENT = "component.hpbar_hud:container"
        private const val GAZE_GLOW_COLOUR = 0x4243A1
        private const val GAZE_CHARGE_SYNTH = "synth.dt2_duke_sight_attack_charge_01"
        private const val GAZE_RESOLVE_SYNTH = "synth.ice_barrage_impact"
        private const val GAZE_FREEZE_SPOTANIM = "spotanim.ice_barrage_impact"
        private const val GAZE_FREEZE_SPOTANIM_SLOT = 2
        private const val GAZE_FREEZE_TICKS = 8
        private const val GAZE_HIT_DELAY = 2
        private val GAZE_DAMAGE = 60..101

        // UNVERIFIED: the lower bound is scaled up from the normal fight.
        private val GAZE_DAMAGE_AWAKENED = 72..121

        private const val STANDARD_ATTACK = "duke_sucellus.standard_attack"
        private const val GAS_FLARE_CAST = "duke_sucellus.gas_flare_cast"
        private const val GAS_FLARE_REPEAT_CAST = "duke_sucellus.gas_flare_repeat_cast"
        private const val GAS_FLARE_SEQ = "seq.npc_duke_sucellus01_magic_attack_faster01"
        private const val GAS_FLARE_SYNTH = "synth.akd_xamphur_magic_attack"
        private const val GAS_FLARE_PROJECTILE = "spotanim.projanim_duke_spit_01"
        private const val GAS_PROJECTILE_START_HEIGHT = 87
        private const val GAS_PROJECTILE_END_HEIGHT = 0
        private const val GAS_PROJECTILE_DELAY = 20
        private const val GAS_PROJECTILE_TRAVEL = 70
        private const val GAS_PROJECTILE_ANGLE = 5
        private const val GAS_PROJECTILE_PROGRESS = 32
        private const val FLARE_RECOVERY = 4
        private const val FLARE_RECOVERY_ENRAGED = 3
        private const val FIRST_FLARE_ATTACKS = 8
        private const val FLARE_ATTACKS_HIGH_HP = 5
        private const val FLARE_ATTACKS_MID_HP = 4
        private const val FLARE_ATTACKS_LOW_HP = 3
        private const val FLARE_SLOW_HP = 0.75
        private const val FLARE_ECHO_HP = 0.5
        private const val FLARE_BARRAGE_HP = 0.76
        private const val FLARE_ATTACKS_VARN = "varn.duke_flare_attacks"
        private const val FLARE_THRESHOLD_VARN = "varn.duke_flare_threshold"
        private const val AFTER_GAZE_VARN = "varn.duke_after_gaze"

        private const val BILE_HP = 0.65
        private const val ORB_HP = 1.0 / 3

        private const val GAS_VENT_NPC = "npc.duke_vent_spotanim_npc"
        private const val GAS_VENT_SPAWN_SPOTANIM = "spotanim.spotanim_duke_vent_01_spawn_01"
        private const val GAS_VENT_IDLE_SPOTANIM = "spotanim.spotanim_duke_vent_01_idle_01"
        private const val GAS_VENT_DESPAWN_SPOTANIM = "spotanim.spotanim_duke_vent_01_despawn_01"
        private const val GAS_VENT_SYNTH = "synth.cave_bubble_2"
        private const val GAS_VENT_SYNTH_RADIUS = 3
        private const val GAS_VENT_SPAWN_SPOTANIM_DELAY = 30
        private const val GAS_VENT_SPAWN_TICKS = 2
        private const val GAS_VENT_IDLE_TICKS = 2
        private const val GAS_VENT_DESPAWN_TICKS = 12
        private const val GAS_VENT_IDLE_INTERVAL = 2
        private const val GAS_VENT_LIFESPAN = 16
        private const val GAS_VENT_DESPAWN_DURATION = GAS_VENT_LIFESPAN + 1
        private const val GAS_CLOUD_RADIUS = 1
        private const val GAS_PRAYER_DRAIN = 4
        private const val WARD_PRAYER_DRAIN_PERCENT = 67
        private const val WARD_OF_ARCEUUS_VARBIT = "varbit.ward_of_arceuus_active"
        private const val GAS_HIT_DELAY = 1
        private val GAS_DAMAGE = 0..12
        private val GAS_DAMAGE_AWAKENED = 0..27

        private val VENT_OFFSETS: List<Pair<Int, Int>> =
            buildList {
                for (col in 0..2) {
                    for (row in 0..2) {
                        add(col * 3 to -10 + row * 4)
                    }
                }
            }
    }
}

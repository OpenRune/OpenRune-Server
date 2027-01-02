package org.rsmod.content.bosses.muspah

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import org.rsmod.api.bossbar.plugin.BossHpBarScript
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ImpactRounding
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.events.PlayerHitEvents
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.table.MuspahStartSpikesRow
import org.rsmod.api.table.MuspahTeleportStopsRow
import org.rsmod.content.bosses.muspah.MuspahInstance.Companion.SPAWN_TEMPLATE_COORD
import org.rsmod.content.skills.magic.arceuus.afflictCorruption
import org.rsmod.content.skills.magic.arceuus.rollCorruption
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.entity.util.EntityExactMove
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.spot.EntitySpotanim
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Translation
import org.rsmod.plugin.scripts.ScriptContext

class Muspah
@Inject
constructor(
    deps: BossDeps,
    private val locRepo: LocRepository,
    private val playerRepo: PlayerRepository,
    private val npcList: NpcList,
    private val bossHpBar: BossHpBarScript,
) : BossPluginScript(deps) {

    private val logger = InlineLogger()

    private val rangedId by lazy { "npc.muspah".asRSCM(RSCMType.NPC) }
    private val meleeId by lazy { "npc.muspah_melee".asRSCM(RSCMType.NPC) }
    private val teleportId by lazy { "npc.muspah_teleport".asRSCM(RSCMType.NPC) }
    private val soulsplitId by lazy { "npc.muspah_soulsplit".asRSCM(RSCMType.NPC) }
    private val finalId by lazy { "npc.muspah_final".asRSCM(RSCMType.NPC) }
    private val projectileHazardId by lazy { "npc.muspah_projectile".asRSCM(RSCMType.NPC) }

    private val liveFormIds by lazy {
        setOf(rangedId, meleeId, teleportId, soulsplitId, finalId)
    }

    private val fights = mutableMapOf<Int, MuspahFight>()

    private fun fightFor(npc: Npc): MuspahFight = fights.getOrPut(npc.slotId) { MuspahFight() }

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onModifyHit = { onMuspahHit(npc, hit) },
            onCombatTick = { updateMeleeStillness(npc) },
        )

        deps.extensionRegistry.register("muspah_melee_hit") { _, npc, target, _ ->
            val stillTicks = npc.vars[MELEE_STILL_TICKS_VARN]
            val stillBonus = (stillTicks * MELEE_STILL_DAMAGE_PER_TICK).coerceAtMost(MELEE_STILL_DAMAGE_CAP)
            val penetration =
                (stillTicks * MELEE_STILL_PENETRATION_PER_TICK).coerceAtMost(MELEE_STILL_PENETRATION_CAP)
            val lands = deps.accuracy.rollMeleeAccuracy(npc, target, MeleeAttackType.Stab, deps.random)
            val damage = if (lands) deps.random.of(MELEE_MAX_HIT + stillBonus + 1) else 0
            target.finishNpcHit(npc, MELEE_HIT_DELAY, HitType.Melee, damage, deps.playerHitModifier, penetration)
        }

        registerAbilityHandlers()

        for (formId in liveFormIds) {
            val type = ServerCacheManager.getNpc(formId) ?: continue
            onNpcHit(type) {
                if (formId == soulsplitId) {
                    applyShieldHit(npc, hit)
                    resolveSoulsplitShield(npc)
                }
                if (npc.hitpoints <= 0) {
                    deps.worldQueues.add(SPIKE_DEATH_CLEANUP_DELAY) {
                        fights.remove(npc.slotId)?.let(::clearSpikes)
                    }
                }
            }
        }

        onEvent<NpcStateEvents.Create> { if (npc.type.id == rangedId) beginFight(npc) }
        onEvent<NpcStateEvents.Respawn> { if (npc.type.id == rangedId) beginFight(npc) }
        onEvent<NpcStateEvents.Delete> {
            if (npc.visType.id in liveFormIds) fights.remove(npc.slotId)?.let(::clearSpikes)
        }

        onEvent<PlayerHitEvents.Impact> {
            onSoulsplitHit(hit)
            corruptOnMagicHit(player, hit)
        }
    }

    private fun beginFight(npc: Npc) {
        fights.remove(npc.slotId)?.let(::clearSpikes)
        val encounter = deps.encounterRegistry.of(npc)
        val opensInMelee = deps.random.of(2) == 0
        npc.vars["varn.muspah_opened_in_melee"] = if (opensInMelee) 1 else 0
        if (opensInMelee) encounter.transitionTo(PHASE_MELEE, deps.mapClock.cycle)
        encounter.nextAttackTick = deps.mapClock.cycle + FIRST_ATTACK_DELAY
        npc.anim(SPAWN_SEQ)
        for (player in deps.playerList) {
            if (player.coords.chebyshevDistance(npc.coords) <= BOSS_BAR_RADIUS) {
                player.soundSynth(SPAWN_SYNTH, 1, SPAWN_SYNTH_DELAY)
            }
        }
        val tiles = pickRandom(START_SPIKES, START_SPIKE_COUNT).map { npc.arenaTile(it) }
        deps.worldQueues.add(SPIKE_PRE_DELAY) { raiseSpikes(npc, tiles) }
        watchSpikes(npc, fightFor(npc))
    }

    private fun corruptOnMagicHit(player: Player, hit: Hit) {
        if (!hit.isFromNpc || hit.type != HitType.Magic) return
        val npc = hit.resolveNpcSource(npcList) ?: return
        if (npc.visType.id !in liveFormIds) return
        player.afflictCorruption(CORRUPTION_BASE_DRAIN)
    }

    private fun onSoulsplitHit(hit: Hit) {
        if (!hit.isFromNpc) return
        val npc = hit.resolveNpcSource(npcList) ?: return
        if (npc.visType.id != soulsplitId) return
        deps.worldQueues.add(SOULSPLIT_HEAL_DELAY) {
            if (!npc.isSlotAssigned || npc.visType.id != soulsplitId) return@add
            soulSplitHeal(npc, hit.damage)
            resolveSoulsplitShield(npc)
        }
    }

    private fun clearSpikes(fight: MuspahFight) {
        val spikes = fight.activeSpikes.toList()
        fight.activeSpikes.clear()
        if (spikes.isEmpty()) return
        val despawnSeqId = SPIKE_DESPAWN_SEQ.asRSCM(RSCMType.SEQ)
        val despawnAnim = ServerCacheManager.getAnim(despawnSeqId)
        val despawnTicks = despawnAnim?.tickDuration ?: 1
        spikes.forEach {
            deps.worldRepo.locAnim(it, SPIKE_DESPAWN_SEQ)
        }
        deps.worldQueues.add(despawnTicks) {
            spikes.forEach { locRepo.del(it, Int.MAX_VALUE) }
        }
    }

    private fun updateMeleeStillness(npc: Npc) {
        val fight = fightFor(npc)
        if (npc.coords == fight.lastCoords) {
            npc.vars[MELEE_STILL_TICKS_VARN] =
                (npc.vars[MELEE_STILL_TICKS_VARN] + 1).coerceAtMost(MELEE_STILL_TICKS_CAP)
        } else {
            fight.lastCoords = npc.coords
            npc.vars[MELEE_STILL_TICKS_VARN] = 0
        }
    }

    override val spec: BossSpec by lazy {
        val teleportDuration = TELEPORT_WINDUP_TICKS + TELEPORT_STEP_TICKS * (TELEPORT_COUNT + 1)

        boss("npc.muspah", "npc.muspah_melee", "npc.muspah_teleport", "npc.muspah_soulsplit", "npc.muspah_final") {
            stats(attackRate = RANGED_ATTACK_RATE)

            fun rangedAttack(name: String, maxHit: Int) =
                ability(name) {
                    anim("seq.npc_muspah_attack_ranged_01")
                    soundTo("synth.sotn_muspah_range_roar_charge_03", delay = 2)
                    soundTo("synth.sotn_muspah_attack_ranged_projectile_01", delay = 21)
                    soundTo("synth.sotn_muspah_attack_ranged_whoosh_01", delay = 22)
                    projectile {
                        spotanim = "spotanim.projectile_muspah_attack_ranged_01"
                        config = RANGED_PROJECTILE_CONFIG
                        hit {
                            delay = RANGED_HIT_DELAY
                            damage(DamageExpr.Accuracy(on = DamageExpr.Roll(0..maxHit)))
                            type(Ranged)
                            penetration(RANGED_PRAYER_PENETRATION)
                            spotanim(RANGED_IMPACT_SPOTANIM, onAccuracy = true)
                            hitSound("synth.sotn_muspah_ranged_attack_impact_02")
                        }
                    }
                }

            val meleeHit =
                ability("melee_hit") {
                    anim("seq.npc_muspah_attack_melee_01")
                    soundTo("synth.sotn_muspah_melee_hit_impact_01", delay = 30)
                    include(external("muspah_melee_hit"))
                }

            fun magicAttack(name: String, maxHit: Int) =
                ability(name) {
                    anim("seq.npc_muspah_attack_magic_01")
                    spotanim("spotanim.vfx_muspah_attack_magic_01")
                    soundTo("synth.sotn_muspah_magic_attack_screech_03", delay = 2)
                    soundTo("synth.sotn_muspah_magic_purple_charge_04", delay = 11)
                    soundTo("synth.sotn_muspah_death_stepback_01", delay = 22)
                    soundTo("synth.sotn_muspah_attack_magic_claw_impact_02", delay = 87)
                    soundTo("synth.sotn_muspah_attack_magic_claw_impact_rumble_01", delay = 88)
                    delay(MAGIC_PROJECTILE_WINDUP)
                    soundTo("synth.sotn_muspah_mage_projectile_travel_01", delay = 24)
                    projectile {
                        spotanim = MAGIC_PROJECTILE_SPOTANIM
                        config = MAGIC_PROJECTILE_CONFIG
                        resolveOnImpact = true
                        impactRounding = ImpactRounding.Up
                        hit {
                            damage(DamageExpr.Accuracy(on = DamageExpr.Roll(0..maxHit)))
                            type(Magic)
                            spotanim(MAGIC_IMPACT_SPOTANIM, height = MAGIC_IMPACT_HEIGHT, onAccuracy = true)
                            hitSound("synth.sotn_muspah_mage_attack_impact_01")
                        }
                    }
                }

            val rangedAttack = rangedAttack("ranged_attack", RANGED_MAX_HIT)
            val magicAttack = magicAttack("magic_attack", MAGIC_MAX_HIT)
            val empoweredRanged = rangedAttack("empowered_ranged_attack", EMPOWERED_RANGED_MAX_HIT)
            val empoweredMagic = magicAttack("empowered_magic_attack", EMPOWERED_MAGIC_MAX_HIT)

            val shieldDrain = after(SHIELD_SELF_DRAIN_DELAY, external("muspah_shield_self_drain"))
            val shieldedRanged = ability("shielded_ranged", sequence(shieldDrain, run(empoweredRanged)))
            val shieldedMagic = ability("shielded_magic", sequence(shieldDrain, run(empoweredMagic)))

            val toMelee = ability(ABILITY_TO_MELEE, formTransform(PHASE_MELEE))
            val toRanged = ability(ABILITY_TO_RANGED, formTransform(PHASE_RANGED))

            val homingSpike =
                ability(
                    ABILITY_HOMING_SPIKE,
                    sequence(anim(HOMING_SPIKE_SEQ), external("muspah_homing_spikes")),
                )

            val cloudTeleport =
                ability(
                    ABILITY_CLOUD_TELEPORT,
                    sequence(
                        resetSwitchCounters(),
                        extendSpecialCooldown(teleportDuration + SPECIAL_COOLDOWN_BUFFER),
                        anim(TELEPORT_DISAPPEAR_SEQ),
                        spotanim(TELEPORT_DISAPPEAR_SPOTANIM),
                        teleportDisappearSounds(),
                        wait(TELEPORT_WINDUP_TICKS),
                        transmog("npc.muspah_teleport", Int.MAX_VALUE),
                        *List(TELEPORT_COUNT) { teleportStrike(TELEPORT_ROUTE[it % TELEPORT_ROUTE.size]) }
                            .toTypedArray(),
                        wait(TELEPORT_STEP_TICKS),
                        teleport(arenaTile(TELEPORT_RETURN.tile)),
                        anim(TELEPORT_APPEAR_SEQ),
                        spotanim(TELEPORT_APPEAR_SPOTANIM),
                        whenever(InPhase(PHASE_RANGED), transitionTo(PHASE_RANGED), transitionTo(PHASE_MELEE)),
                        faceTarget(),
                        nextAttackIn(ATTACK_RATE),
                    ),
                )

            val finalShockwave =
                ability(
                    ABILITY_FINAL_SHOCKWAVE,
                    sequence(
                        lockMovement(),
                        anim(TELEPORT_DISAPPEAR_SEQ),
                        spotanim(TELEPORT_DISAPPEAR_SPOTANIM),
                        teleportDisappearSounds(),
                        wait(TELEPORT_WINDUP_TICKS),
                        teleport(spawnTile()),
                        anim(TELEPORT_APPEAR_SEQ),
                        spotanim(TELEPORT_APPEAR_SPOTANIM),
                        wait(FINAL_TELEPORT_TO_WINDUP_DELAY),
                        anim(FINAL_WINDUP_SEQ),
                        spotanim(FINAL_WINDUP_SPOTANIM_START),
                        shockwaveSounds(),
                        wait(SHOCKWAVE_WINDUP_TICKS),
                        spotanim(FINAL_WINDUP_SPOTANIM_RELEASE),
                        external("muspah_shockwave_release"),
                        wait(FINAL_SHOCKWAVE_RECOVER_TICKS),
                        unlockMovement(),
                        transitionTo(PHASE_SOULSPLIT),
                        setVarn("varn.immune_melee", 1),
                        setVarn("varn.immune_ranged", 1),
                        setVarn("varn.immune_magic", 1),
                        external("muspah_soulsplit_enter"),
                        faceTarget(),
                        nextAttackIn(ATTACK_RATE),
                    ),
                )

            val toFinal =
                ability(
                    ABILITY_TO_FINAL,
                    sequence(
                        transitionTo(PHASE_FINAL),
                        setVarn("varn.muspah_final_attacks", 0),
                        external("muspah_final_enter"),
                        external("muspah_grow_spikes"),
                        nextAttackIn(ATTACK_RATE),
                    ),
                )

            val countFinalAttack =
                sequence(
                    addVarn("varn.muspah_final_attacks", 1),
                    whenever(
                        varnAtLeast("varn.muspah_final_attacks", FINAL_SPIKE_ATTACK_INTERVAL),
                        sequence(
                            setVarn("varn.muspah_final_attacks", 0),
                            external("muspah_grow_spikes"),
                        ),
                    ),
                )
            val finalRanged = ability("final_ranged", sequence(countFinalAttack, run(empoweredRanged)))
            val finalMagic = ability("final_magic", sequence(countFinalAttack, run(empoweredMagic)))

            val inRangedOrMelee = InPhase(PHASE_RANGED) or InPhase(PHASE_MELEE)
            val finalTriggered = varnIs("varn.muspah_final_triggered", 1)
            val shockwaveReady = inRangedOrMelee and finalTriggered
            val shieldBroken = InPhase(PHASE_SOULSPLIT) and varnIs("varn.muspah_shield_broken", 1)

            val spikeUsed = Condition.AbilityUsed(ABILITY_HOMING_SPIKE)
            val cloudUsed = Condition.AbilityUsed(ABILITY_CLOUD_TELEPORT)
            val specialOffCooldown =
                varnIs("varn.muspah_special_cooldown_end", 0) or
                    varnExpired("varn.muspah_special_cooldown_end")
            val specialReady =
                inRangedOrMelee and Condition.Not(finalTriggered) and specialOffCooldown
            val openedInMelee = varnIs("varn.muspah_opened_in_melee", 1)
            val atPrimary = HpBelow(SPECIAL_HP_PRIMARY)
            val atFallback = HpBelow(SPECIAL_HP_FALLBACK)

            val spikeReady =
                specialReady and ((openedInMelee and atPrimary) or (cloudUsed and atFallback))
            val cloudReady =
                specialReady and
                    ((Condition.Not(openedInMelee) and atPrimary) or (spikeUsed and atFallback))

            val rangedSwitchReady = switchReady(PHASE_RANGED, RANGED_SWITCH_DAMAGE)
            val meleeSwitchReady = switchReady(PHASE_MELEE, MELEE_SWITCH_DAMAGE)

            phase(PHASE_RANGED, transmog = "npc.muspah") {
                forceWhen(shockwaveReady, finalShockwave, once = true)
                forceWhen(spikeReady, homingSpike, once = true)
                forceWhen(cloudReady, cloudTeleport, once = true)
                forceWhen(rangedSwitchReady, toMelee)
                weightedSelectorRandom {
                    +random(rangedAttack, weight = RANGED_ATTACK_WEIGHT)
                    +random(magicAttack, weight = MAGIC_ATTACK_WEIGHT, requires = notAfter(magicAttack))
                }
            }

            phase(PHASE_MELEE, transmog = "npc.muspah_melee", attackRate = ATTACK_RATE) {
                forceWhen(shockwaveReady, finalShockwave, once = true)
                forceWhen(spikeReady, homingSpike, once = true)
                forceWhen(cloudReady, cloudTeleport, once = true)
                forceWhen(meleeSwitchReady, toRanged)
                weightedSelectorRandom { +random(meleeHit, weight = 1, requires = WithinMeleeRange) }
            }

            phase(PHASE_SOULSPLIT, transmog = "npc.muspah_soulsplit", attackRate = ATTACK_RATE) {
                forceWhen(shieldBroken, toFinal, once = true)
                weightedSelectorRandom {
                    +random(shieldedRanged, weight = RANGED_ATTACK_WEIGHT)
                    +random(shieldedMagic, weight = MAGIC_ATTACK_WEIGHT, requires = notAfter(shieldedMagic))
                }
            }

            phase(PHASE_FINAL, transmog = "npc.muspah_final", attackRate = ATTACK_RATE) {
                weightedSelectorRandom {
                    +random(finalRanged, weight = RANGED_ATTACK_WEIGHT)
                    +random(finalMagic, weight = MAGIC_ATTACK_WEIGHT, requires = notAfter(finalMagic))
                }
            }
        }
    }

    private fun notAfter(ability: AbilityRef) = Condition.Not(lastAbility(ability))

    private fun arenaTile(tile: CoordGrid) =
        spawnTile(tile.x - SPAWN_TEMPLATE_COORD.x, tile.z - SPAWN_TEMPLATE_COORD.z)

    private fun Npc.arenaTile(tile: CoordGrid): CoordGrid =
        spawnCoords.translate(tile.x - SPAWN_TEMPLATE_COORD.x, tile.z - SPAWN_TEMPLATE_COORD.z)

    private fun teleportStrike(stop: MuspahTeleportStopsRow): Effect =
        sequence(
            wait(TELEPORT_STEP_TICKS),
            teleport(arenaTile(stop.tile)),
            faceTile(spawnTile(1, 0)),
            anim("seq.npc_muspah_teleport_attack_01"),
            spotanim("spotanim.vfx_muspah_teleport_attack_01"),
            soundTo("synth.sotn_muspah_teleport_attack_smoke_01"),
            external("muspah_lightning_clouds", params = stop),
        )

    private fun teleportDisappearSounds(): Effect =
        sequence(
            soundTo("synth.sotn_muspah_teleport_disappear_woosh_02", delay = 11),
            soundTo("synth.sotn_muspah_teleport_disappear_smoke_01", delay = 12),
            soundTo("synth.sotn_muspah_teleport_disappear_low_thud_01", delay = 13),
            soundTo("synth.sotn_muspah_teleport_disappear_low_mid_whoosh_01", delay = 14),
        )

    private fun shockwaveSounds(): Effect =
        sequence(
            soundTo("synth.sotn_muspah_magic_attack_screech_04", delay = 2),
            soundTo("synth.sotn_muspah_magic_explosion_electric_charge_04", delay = 3),
            soundTo("synth.sotn_muspah_explosion_backstep_01", delay = 19),
            soundTo("synth.sotn_muspah_explosion_backstep_02", delay = 29),
            soundTo("synth.sotn_muspah_magic_attack_projectile_01", delay = 126),
            soundTo("synth.sotn_muspah_attack_magic_claw_impact_02", delay = 137),
            soundTo("synth.sotn_muspah_attack_magic_claw_impact_rumble_01", delay = 140),
            soundTo("synth.sotn_muspah_explosion_frontstep_01", delay = 164),
        )

    private fun formTransform(phase: String) =
        sequence(
            resetSwitchCounters(),
            extendSpecialCooldown(TRANSFORM_ANIM_DELAY + SPECIAL_COOLDOWN_BUFFER),
            anim(TRANSFORM_DISAPPEAR_SEQ),
            wait(TRANSFORM_ANIM_DELAY),
            transitionTo(phase),
            spotanim(TRANSFORM_APPEAR_SPOTANIM),
            anim(TRANSFORM_APPEAR_SEQ),
            resetSwitchCounters(),
            external("muspah_grow_spikes"),
        )

    private fun resetSwitchCounters() =
        sequence(
            setVarn("varn.muspah_damage_since_switch", 0),
            setVarn("varn.muspah_hits_since_switch", 0),
        )

    private fun extendSpecialCooldown(ticks: Int) =
        setVarn(
            "varn.muspah_special_cooldown_end",
            varn("varn.muspah_special_cooldown_end") atLeast (Now + ticks),
        )

    private fun switchReady(phase: String, damageThreshold: Int): Condition {
        val switchedBefore =
            Condition.AbilityUsed(ABILITY_TO_MELEE) or Condition.AbilityUsed(ABILITY_TO_RANGED)
        return InPhase(phase) and
            Condition.Not(varnIs("varn.muspah_final_triggered", 1)) and
            (Condition.Not(switchedBefore) or varnAtLeast("varn.muspah_hits_since_switch", SWITCH_MIN_HITS)) and
            varnAtLeast("varn.muspah_damage_since_switch", damageThreshold)
    }

    private fun registerAbilityHandlers() {
        val handlers = deps.extensionRegistry

        handlers.register("muspah_grow_spikes") { _, npc, target, _ ->
            if (npc.isValidTarget() && target.isValidTarget()) growSpikes(npc, target)
        }
        handlers.register("muspah_homing_spikes") { _, npc, target, _ ->
            if (npc.isValidTarget() && target.isValidTarget()) beginHomingSpikes(npc, target)
        }
        handlers.register("muspah_lightning_clouds") { _, npc, _, params ->
            if (npc.isValidTarget()) spawnClouds(npc, params as MuspahTeleportStopsRow)
        }
        handlers.register("muspah_shield_self_drain") { _, npc, _, _ ->
            if (npc.visType.id == soulsplitId) {
                drainShield(npc, SHIELD_SELF_DRAIN)
                resolveSoulsplitShield(npc)
            }
        }
        handlers.register("muspah_shockwave_release") { _, npc, _, _ -> unleashShockwave(npc) }
        handlers.register("muspah_soulsplit_enter") { _, npc, _, _ ->
            npc.vars["varn.muspah_pre_shield_hp"] = npc.hitpoints
            npc.vars["varn.muspah_pre_shield_max_hp"] = npc.baseHitpointsLvl
            npc.vars["varn.muspah_shield_broken"] = 0
            npc.vars[SHIELD_CORRUPTED_VARN] = 0
            npc.baseHitpointsLvl = SOULSPLIT_SHIELD_POINTS
            npc.hitpoints = SOULSPLIT_SHIELD_POINTS
            npc.vars["varn.muspah_shield_hp"] = SOULSPLIT_SHIELD_POINTS
            empower(npc)
            showShieldHeadbar(npc)
            recolourBossBar(npc)
            syncBossBar(npc)
        }
        handlers.register("muspah_final_enter") { _, npc, _, _ -> recolourBossBar(npc) }
    }

    private fun empower(npc: Npc) {
        npc.defenceLvl = npc.baseDefenceLvl
        npc.rangedLvl = npc.baseRangedLvl * SHIELD_LEVEL_PERCENT / 100
        npc.magicLvl = npc.baseMagicLvl * SHIELD_LEVEL_PERCENT / 100
    }

    private fun onMuspahHit(npc: Npc, hit: HitBuilder) {
        val visId = npc.visType.id
        if (visId !in liveFormIds || !hit.isFromPlayer) return
        val attacker = hit.sourceUid?.let { PlayerUid(it).resolve(deps.playerList) }

        if (visId == soulsplitId) {
            val sourceUid = hit.sourceUid
            val clearMind = hit.type == HitType.Ranged && isShowingClearMind(npc)
            if (attacker != null && sourceUid != null && (hit.damage > 0 || clearMind)) {
                fightFor(npc).pendingShieldHits += PendingShieldHit(sourceUid, hit.damage, clearMind)
            }
            hit.damage = 0
            return
        }

        if (visId == finalId) return

        val hpAfterHit = npc.hitpoints - hit.damage
        if (npc.vars["varn.muspah_final_triggered"] == 1 || hpAfterHit < FINAL_PHASE_HP_THRESHOLD) {
            if (npc.vars["varn.muspah_final_triggered"] == 0) {
                npc.vars["varn.muspah_final_triggered"] = 1
                logger.info { "[muspah] final phase shockwave queued: hp=$hpAfterHit" }
            }
            hit.damage = hit.damage.coerceAtMost((npc.hitpoints - 1).coerceAtLeast(0))
            return
        }

        npc.vars["varn.muspah_damage_since_switch"] += hit.damage
        if (hit.damage > 0) npc.vars["varn.muspah_hits_since_switch"]++
    }

    /** An enchanted sapphire bolt that triggers shows its graphic on the target before the hit is queued. */
    private fun isShowingClearMind(npc: Npc): Boolean =
        npc.pendingSpotanims.any { EntitySpotanim(it).isType(CLEAR_MIND_SPOTANIM) }

    private fun applyShieldHit(npc: Npc, hit: Hit) {
        if (!hit.isFromPlayer) return
        val attacker = hit.resolvePlayerSource(deps.playerList) ?: return
        val pending = fightFor(npc).pendingShieldHits
        val index = pending.indexOfFirst { it.sourceUid == attacker.uid.packed }
        if (index < 0) return
        val landed = pending.removeAt(index)
        if (attacker.vars["varbit.prayer_smite"] == 1) {
            drainShield(npc, landed.damage * SMITE_SHIELD_DRAIN_PERCENT / 100)
        }
        if (landed.clearMind) drainShield(npc, npc.rangedLvl / CLEAR_MIND_LEVELS_PER_POINT)
        corruptShield(npc, attacker)
    }

    private fun corruptShield(npc: Npc, attacker: Player) {
        if (npc.vars[SHIELD_CORRUPTED_VARN] == 1 || npc.vars["varn.muspah_shield_broken"] == 1) return
        val strike = attacker.rollCorruption(deps.random) ?: return
        npc.vars[SHIELD_CORRUPTED_VARN] = 1
        for (step in 1..strike.steps) {
            deps.worldQueues.add(step * strike.intervalTicks) {
                if (!npc.isSlotAssigned || npc.visType.id != soulsplitId) return@add
                if (npc.vars[SHIELD_CORRUPTED_VARN] != 1) return@add
                drainShield(npc, strike.drainAt(step), hitmark_groups.corruption.lit)
                if (step == strike.steps) npc.vars[SHIELD_CORRUPTED_VARN] = 0
            }
        }
    }

    private fun drainShield(
        npc: Npc,
        amount: Int,
        hitmark: String = hitmark_groups.prayer_drain.tint!!,
    ) {
        val shieldHp = npc.vars["varn.muspah_shield_hp"]
        val drained = minOf(amount, shieldHp)
        npc.vars["varn.muspah_shield_hp"] = shieldHp - drained
        if (shieldHp - drained <= 0) {
            npc.vars["varn.muspah_shield_broken"] = 1
            deps.encounterRegistry.of(npc).nextAttackTick = deps.mapClock.cycle
            resolveSoulsplitShield(npc)
        } else {
            npc.hitpoints = shieldHp - drained
        }
        if (drained <= 0) return
        showShieldHitmark(npc, hitmark, drained)
    }

    private fun soulSplitHeal(npc: Npc, damage: Int) {
        if (npc.vars["varn.muspah_shield_broken"] == 1) return
        val shieldHp = npc.vars["varn.muspah_shield_hp"]
        val healed = minOf(damage / 2, SOULSPLIT_SHIELD_POINTS - shieldHp)
        if (healed <= 0) return
        npc.vars["varn.muspah_shield_hp"] = shieldHp + healed
        npc.hitpoints = shieldHp + healed
        showShieldHitmark(npc, hitmark_groups.heal.lit, healed)
    }

    private fun showShieldHitmark(npc: Npc, hitmarkName: String, amount: Int) {
        val hitmark = hitmarkName.asRSCM(RSCMType.HITMARK)
        npc.showHitmark(
            Hitmark.fromNoSource(
                self = hitmark,
                source = hitmark,
                public = hitmark,
                damage = amount,
                delay = 0,
            )
        )
    }

    private fun recolourBossBar(npc: Npc) {
        for (player in deps.playerList) {
            if (player.coords.chebyshevDistance(npc.coords) <= BOSS_BAR_RADIUS) {
                bossHpBar.onRecolour(player, npc)
            }
        }
    }

    private fun resolveSoulsplitShield(npc: Npc) {
        if (npc.vars["varn.muspah_shield_broken"] == 1) {
            clearStyleImmunity(npc)
            npc.baseHitpointsLvl = npc.vars["varn.muspah_pre_shield_max_hp"]
            npc.hitpoints = npc.vars["varn.muspah_pre_shield_hp"]
        } else {
            npc.hitpoints = npc.vars["varn.muspah_shield_hp"]
            showShieldHeadbar(npc)
        }
        syncBossBar(npc)
    }

    private fun syncBossBar(npc: Npc) {
        for (player in deps.playerList) {
            if (player.coords.chebyshevDistance(npc.coords) <= BOSS_BAR_RADIUS) {
                bossHpBar.onUpdate(player, npc)
            }
        }
    }

    private fun clearStyleImmunity(npc: Npc) {
        npc.vars["varn.immune_melee"] = 0
        npc.vars["varn.immune_ranged"] = 0
        npc.vars["varn.immune_magic"] = 0
    }

    private fun showShieldHeadbar(npc: Npc) {
        val headbar = npc.visHeadbar(params.headbar)
        val fill = npc.hitpoints * headbar.segments / SOULSPLIT_SHIELD_POINTS
        npc.showHeadbar(
            Headbar.fromNoSource(
                self = headbar.id,
                public = headbar.id,
                startFill = fill,
                endFill = fill,
                startTime = 0,
                endTime = 0,
            )
        )
    }

    private fun unleashShockwave(npc: Npc) {
        val origin = npc.coords
        val size = npc.size
        val outerSpot = SpotanimType(SHOCKWAVE_SPOTANIM_OUTER.asRSCM(RSCMType.SPOTANIM))
        val innerSpot = SpotanimType(SHOCKWAVE_SPOTANIM_INNER.asRSCM(RSCMType.SPOTANIM))

        val alreadyHit = mutableSetOf<PlayerUid>()
        for (endpoint in shockwavePerimeter(origin, size, SHOCKWAVE_RADIUS)) {
            for (tile in shockwaveRayTiles(origin, size, endpoint)) {
                val distance = bboxChebyshevDistance(origin, size, tile)
                val delay = distance * SHOCKWAVE_DELAY_PER_TILE
                deps.worldRepo.spotanimMap(outerSpot, tile, 0, delay)
                deps.worldRepo.spotanimMap(innerSpot, tile, 0, delay + SHOCKWAVE_ECHO_OFFSET)

                val occupant = deps.playerList.firstOrNull { it.coords == tile && it.hitpoints > 0 }
                if (occupant != null && alreadyHit.add(occupant.uid)) {
                    val ticks = (delay / CLIENT_CYCLES_PER_TICK).coerceAtLeast(1)
                    deps.worldQueues.add(ticks) {
                        if (occupant.isValidTarget()) {
                            val damage = deps.random.of(SHOCKWAVE_DAMAGE)
                            occupant.finishNpcHit(npc, 1, HitType.Typeless, damage, deps.playerHitModifier)
                        }
                    }
                }

                if (isShockwaveBlocked(tile)) break
            }
        }
    }

    private fun shockwavePerimeter(origin: CoordGrid, size: Int, radius: Int): List<CoordGrid> {
        val center = origin.translate(size / 2, size / 2)
        val tiles = mutableListOf<CoordGrid>()
        for (dx in -radius..radius) {
            tiles += center.translate(dx, -radius)
            tiles += center.translate(dx, radius)
        }
        for (dz in -radius + 1 until radius) {
            tiles += center.translate(-radius, dz)
            tiles += center.translate(radius, dz)
        }
        return tiles
    }

    private fun shockwaveRayTiles(origin: CoordGrid, size: Int, endpoint: CoordGrid): List<CoordGrid> {
        val center = origin.translate(size / 2, size / 2)
        val tiles = mutableListOf<CoordGrid>()
        var x = center.x
        var z = center.z
        val dx = kotlin.math.abs(endpoint.x - x)
        val dz = kotlin.math.abs(endpoint.z - z)
        val stepX = if (x < endpoint.x) 1 else -1
        val stepZ = if (z < endpoint.z) 1 else -1
        var err = dx - dz

        fun addTile(tx: Int, tz: Int) {
            val tile = CoordGrid(tx, tz, center.level)
            if (bboxChebyshevDistance(origin, size, tile) > 0) tiles += tile
        }

        addTile(x, z)
        while (x != endpoint.x || z != endpoint.z) {
            val e2 = 2 * err
            val stepsX = e2 > -dz
            val stepsZ = e2 < dx
            if (stepsX) {
                err -= dz
                x += stepX
            }
            if (stepsZ) {
                err += dx
                z += stepZ
            }
            if (stepsX && stepsZ) {
                addTile(x - stepX, z)
                addTile(x, z - stepZ)
            }
            addTile(x, z)
        }
        return tiles
    }

    private fun bboxChebyshevDistance(origin: CoordGrid, size: Int, tile: CoordGrid): Int {
        val minX = origin.x
        val maxX = origin.x + size - 1
        val minZ = origin.z
        val maxZ = origin.z + size - 1
        val dx = when {
            tile.x < minX -> minX - tile.x
            tile.x > maxX -> tile.x - maxX
            else -> 0
        }
        val dz = when {
            tile.z < minZ -> minZ - tile.z
            tile.z > maxZ -> tile.z - maxZ
            else -> 0
        }
        return maxOf(dx, dz)
    }

    private fun isShockwaveBlocked(coord: CoordGrid): Boolean =
        deps.collision.isWalkBlocked(coord) || locRepo.findLoc(coord, SPIKE_LOC)

    private fun spawnClouds(npc: Npc, stop: MuspahTeleportStopsRow) {
        val type = ServerCacheManager.getNpc(projectileHazardId) ?: return
        val count = deps.random.of(stop.minClouds..stop.maxClouds)
        for ((tile, driftX, driftZ) in pickRandom(stop.clouds, count)) {
            val cloud = Npc(type, npc.arenaTile(tile))
            cloud.mode = NpcMode.None
            deps.npcRepo.add(cloud, CLOUD_DRIFT_TICKS + 2)
            hitCloudOccupant(cloud)
            driftCloud(cloud, driftX, driftZ, CLOUD_DRIFT_TICKS)
        }
    }

    private fun hitCloudOccupant(cloud: Npc) {
        val occupant = deps.playerList.firstOrNull { it.coords == cloud.coords && it.hitpoints > 0 } ?: return
        val damage = deps.random.of(CLOUD_DAMAGE)
        occupant.finishNpcHit(cloud, 1, HitType.Typeless, damage, deps.playerHitModifier)
    }

    private fun driftCloud(cloud: Npc, driftX: Int, driftZ: Int, ticksLeft: Int) {
        deps.worldQueues.add(1) {
            if (!cloud.isSlotAssigned) return@add
            val dest = cloud.coords.translate(driftX, driftZ)
            if (ticksLeft == 0 || dest == cloud.coords || deps.collision.isWalkBlocked(dest)) {
                burstCloud(cloud)
                return@add
            }
            PathingEntityCommon.teleport(cloud, deps.collision, dest)
            hitCloudOccupant(cloud)
            driftCloud(cloud, driftX, driftZ, ticksLeft - 1)
        }
    }

    private fun burstCloud(cloud: Npc) {
        cloud.anim(CLOUD_BURST_SEQ)
        deps.worldRepo.soundArea(cloud.coords, CLOUD_BURST_SYNTH, delay = 10, radius = 4)
        deps.worldQueues.add(1) {
            if (cloud.isSlotAssigned) deps.npcRepo.del(cloud, Int.MAX_VALUE)
        }
    }

    private fun growSpikes(npc: Npc, target: Player) {
        val standing = fightFor(npc).activeSpikes
        val grown =
            pickRandom(standing, standing.size)
                .map { it.coords.translate(GROWTH_DIRECTIONS[deps.random.of(GROWTH_DIRECTIONS.size)]) }
                .filter { !deps.collision.isWalkBlocked(it) }
        val tiles = (grown + target.coords).filter { !locRepo.findLoc(it, SPIKE_LOC) }.toSet()
        val warningSpot = SpotanimType(SPIKE_WARNING_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        tiles.forEach { deps.worldRepo.spotanimMap(warningSpot, it) }
        deps.worldQueues.add(SPIKE_PRE_DELAY) {
            if (raiseSpikes(npc, tiles)) shakeCameraNear(npc)
        }
    }

    private fun raiseSpikes(npc: Npc, tiles: Collection<CoordGrid>): Boolean {
        if (!npc.isValidTarget()) return false
        val spawnSpot = SpotanimType(SPIKE_SPAWN_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        val rising =
            tiles.filter { !locRepo.findLoc(it, SPIKE_LOC) }.map {
                deps.worldRepo.spotanimMap(spawnSpot, it)
                locRepo.add(it, SPIKE_TELEGRAPH_LOC, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
            }
        deps.worldQueues.add(SPIKE_SOLIDIFY_DELAY) {
            if (npc.isValidTarget()) {
                tiles.forEach { spawnSpike(npc, it) }
                hitSpikeOccupants(npc, tiles)
            } else {
                rising.forEach { locRepo.del(it, Int.MAX_VALUE) }
            }
        }
        return true
    }

    private fun <T> pickRandom(options: List<T>, count: Int): List<T> {
        val left = options.toMutableList()
        return List(minOf(count, left.size)) { left.removeAt(deps.random.of(left.size)) }
    }

    private fun shakeCameraNear(npc: Npc) {
        val nearby = deps.playerList.filter { it.coords.chebyshevDistance(npc.coords) <= CAM_SHAKE_RADIUS }
        for (player in nearby) {
            Camera.camShake(player, axis = CamShakeAxis.LEFT_RIGHT, random = CAM_SHAKE_RANDOM_X, amplitude = 0, rate = 0)
            Camera.camShake(player, axis = CamShakeAxis.UP_DOWN, random = CAM_SHAKE_RANDOM_Y, amplitude = 0, rate = 0)
            Camera.camShake(player, axis = CamShakeAxis.FORWARDS_BACKWARDS, random = CAM_SHAKE_RANDOM_Z, amplitude = 0, rate = 0)
        }
        deps.worldQueues.add(CAM_SHAKE_DURATION) {
            for (player in nearby) {
                if (player.isValidTarget()) Camera.camReset(player)
            }
        }
    }

    private fun spawnSpike(npc: Npc, coord: CoordGrid) {
        if (locRepo.findLoc(coord, SPIKE_LOC)) return
        val fight = fightFor(npc)
        val loc = locRepo.add(coord, SPIKE_LOC, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
        fight.activeSpikes += loc
    }

    private fun watchSpikes(npc: Npc, fight: MuspahFight) {
        deps.worldQueues.add(1) {
            if (!npc.isValidTarget() || fights[npc.slotId] !== fight) return@add
            hitSpikeOccupants(npc, fight.activeSpikes.map { it.coords })
            watchSpikes(npc, fight)
        }
    }

    private fun hitSpikeOccupants(npc: Npc, spikes: Collection<CoordGrid>) {
        val occupants = spikes.flatMap { playerRepo.findAll(it) }.filter { it.hitpoints > 0 }
        occupants.forEach { triggerSpikeHit(npc, it) }
    }

    private fun triggerSpikeHit(npc: Npc, player: Player) {
        val hitTicks = fightFor(npc).spikeHitTicks
        val lastHit = hitTicks[player.uid]
        if (lastHit != null && deps.mapClock.cycle < lastHit + SPIKE_HIT_COOLDOWN) return
        hitTicks[player.uid] = deps.mapClock.cycle
        val damage = deps.random.of(SPIKE_DAMAGE)
        player.finishNpcHit(
            npc,
            SPIKE_HIT_DELAY,
            HitType.Typeless,
            damage,
            deps.playerHitModifier,
            defendAnimDelay = null,
        )
        npc.heal((damage * SPIKE_HEAL_FRACTION).toInt(), showHitsplat = true)
        knockbackPlayer(player, knockbackTile(player.coords) ?: player.coords)
    }

    private fun knockbackPlayer(player: Player, dest: CoordGrid) {
        val lead = Translation.between(player.coords, dest)
        PathingEntityCommon.teleport(player, deps.collision, dest)
        player.anim(SPIKE_KNOCKBACK_SEQ)
        player.pendingExactMove =
            EntityExactMove(
                deltaX1 = lead.x,
                deltaZ1 = lead.z,
                deltaX2 = 0,
                deltaZ2 = 0,
                clientDelay1 = 0,
                clientDelay2 = CLIENT_CYCLES_PER_TICK,
                direction = bearing(lead.x, lead.z),
            )
    }

    private fun beginHomingSpikes(npc: Npc, target: Player) {
        val candidates =
            fightFor(npc).activeSpikes.filter {
                it.coords.chebyshevDistance(target.coords) > 1 && !isUnderBoss(npc, it.coords)
            }
        pickRandom(candidates, HOMING_SPIKE_MAX).forEachIndexed { index, spike ->
            deps.worldQueues.add(index + 1) { releaseSpike(npc, target.uid, spike) }
        }
    }

    private fun isUnderBoss(npc: Npc, coord: CoordGrid): Boolean =
        coord.x - npc.coords.x in 0 until npc.size && coord.z - npc.coords.z in 0 until npc.size

    private fun releaseSpike(npc: Npc, targetUid: PlayerUid, spike: LocInfo) {
        if (!canHome(npc) || !fightFor(npc).activeSpikes.remove(spike)) return
        val coord = spike.coords
        locRepo.del(spike, Int.MAX_VALUE)
        val sinking =
            locRepo.add(coord, SPIKE_SINK_LOC, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
        deps.worldRepo.spotanimMap(SpotanimType(SPIKE_SINK_SPOTANIM.asRSCM(RSCMType.SPOTANIM)), coord)
        val expiryTick = deps.mapClock.cycle + HOMING_SPIKE_LIFETIME_TICKS
        advanceHomingSpike(npc, targetUid, sinking, expiryTick)
    }

    private fun canHome(npc: Npc): Boolean = npc.isValidTarget() && npc.vars["varn.muspah_final_triggered"] == 0

    private fun advanceHomingSpike(npc: Npc, targetUid: PlayerUid, loc: LocInfo, expiryTick: Int) {
        deps.worldQueues.add(HOMING_SPIKE_MOVE_INTERVAL) {
            if (!canHome(npc)) {
                locRepo.del(loc, Int.MAX_VALUE)
                return@add
            }

            val target = targetUid.resolve(deps.playerList)
            if (deps.mapClock.cycle >= expiryTick || target == null || !target.isValidTarget()) {
                solidifyHomingSpike(npc, loc)
                return@add
            }

            val next = stepToward(loc.coords, target.coords)
            if (locRepo.findLoc(next, SPIKE_LOC)) {
                advanceHomingSpike(npc, targetUid, loc, expiryTick)
                return@add
            }
            locRepo.del(loc, Int.MAX_VALUE)
            val nextLoc =
                locRepo.add(next, HOMING_SPIKE_LOC, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
            val riseSpot = SpotanimType(HOMING_SPIKE_SPAWN_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
            deps.worldRepo.spotanimMap(riseSpot, next)
            deps.worldRepo.soundArea(next, "synth.sotn_muspah_spike_spawn_02", radius = 3)
            deps.worldRepo.soundArea(next, "synth.sotn_muspah_spike_despawn_02", delay = 30, radius = 3)
            hitSpikeOccupants(npc, listOf(next))
            advanceHomingSpike(npc, targetUid, nextLoc, expiryTick)
        }
    }

    private fun solidifyHomingSpike(npc: Npc, loc: LocInfo) {
        locRepo.del(loc, Int.MAX_VALUE)
        spawnSpike(npc, loc.coords)
        hitSpikeOccupants(npc, listOf(loc.coords))
    }

    private fun stepToward(from: CoordGrid, to: CoordGrid): CoordGrid {
        val dx = to.x - from.x
        val dz = to.z - from.z
        val alongX = from.translate(dx.coerceIn(-1, 1), 0)
        val alongZ = from.translate(0, dz.coerceIn(-1, 1))
        val steps = if (abs(dx) >= abs(dz)) listOf(alongX, alongZ) else listOf(alongZ, alongX)
        return steps.firstOrNull {
            it != from && !deps.collision.isWalkBlocked(it) && !locRepo.findLoc(it, SPIKE_LOC)
        } ?: from
    }

    private fun bearing(dx: Int, dz: Int): Int {
        if (dx == 0 && dz == 0) return 0
        val turns = (atan2(-dx.toDouble(), -dz.toDouble()) / (2 * PI) * ANGLE_STEPS).toInt()
        return ((turns % ANGLE_STEPS) + ANGLE_STEPS) % ANGLE_STEPS
    }

    private fun knockbackTile(from: CoordGrid): CoordGrid? {
        val clear =
            NEIGHBOURS.map { from.translate(it.first, it.second) }.filter {
                !deps.collision.isWalkBlocked(it) && !locRepo.findLoc(it, SPIKE_LOC)
            }
        if (clear.isEmpty()) return null
        return KNOCKBACK_DIRECTIONS.map { from.translate(it) }.firstOrNull { it in clear }
            ?: clear[deps.random.of(clear.size)]
    }

    private class PendingShieldHit(val sourceUid: Int, val damage: Int, val clearMind: Boolean)

    private class MuspahFight {
        val pendingShieldHits: MutableList<PendingShieldHit> = mutableListOf()
        val activeSpikes: MutableList<LocInfo> = mutableListOf()
        val spikeHitTicks: MutableMap<PlayerUid, Int> = mutableMapOf()
        var lastCoords: CoordGrid? = null
    }

    private companion object {
        private const val PHASE_RANGED = "ranged"
        private const val PHASE_MELEE = "melee"
        private const val PHASE_SOULSPLIT = "soulsplit"
        private const val PHASE_FINAL = "final"

        private const val ABILITY_HOMING_SPIKE = "homing_spike"
        private const val ABILITY_CLOUD_TELEPORT = "cloud_teleport"
        private const val ABILITY_TO_MELEE = "to_melee"
        private const val ABILITY_TO_RANGED = "to_ranged"
        private const val ABILITY_FINAL_SHOCKWAVE = "final_shockwave"
        private const val ABILITY_TO_FINAL = "to_final"

        private const val RANGED_ATTACK_RATE = 6
        private const val ATTACK_RATE = 5

        private const val TRANSFORM_DISAPPEAR_SEQ = "seq.npc_muspah_transform_disappear_02"
        private const val TRANSFORM_APPEAR_SEQ = "seq.npc_muspah_transform_appear_02"
        private const val TRANSFORM_APPEAR_SPOTANIM = "spotanim.vfx_muspah_teleport_appear_01"
        private const val TRANSFORM_ANIM_DELAY = 1

        private const val RANGED_SWITCH_DAMAGE = 100
        private const val MELEE_SWITCH_DAMAGE = 80
        private const val SWITCH_MIN_HITS = 4

        private const val SOULSPLIT_SHIELD_POINTS = 75
        private const val SHIELD_LEVEL_PERCENT = 120
        private const val SMITE_SHIELD_DRAIN_PERCENT = 25
        private const val FINAL_SPIKE_ATTACK_INTERVAL = 4
        private const val SHIELD_SELF_DRAIN = 2
        private const val SHIELD_SELF_DRAIN_DELAY = 4
        private const val SOULSPLIT_HEAL_DELAY = 2
        private const val CLEAR_MIND_SPOTANIM = "spotanim.xbows_clear_mind_glowing_spot_anim"
        private const val CLEAR_MIND_LEVELS_PER_POINT = 10
        private const val BOSS_BAR_RADIUS = 30

        private const val SPAWN_SEQ = "seq.npc_muspah_spawn_01"
        private const val SPAWN_SYNTH = "synth.sotn_muspah_spawn_01"
        private const val SPAWN_SYNTH_DELAY = 2
        private const val FIRST_ATTACK_DELAY = 7

        private const val RANGED_MAX_HIT = 32
        private const val EMPOWERED_RANGED_MAX_HIT = 38
        private const val RANGED_PRAYER_PENETRATION = 15
        private const val RANGED_IMPACT_SPOTANIM = "spotanim.muspah_range_impact"
        private const val MELEE_MAX_HIT = 34
        private const val MELEE_HIT_DELAY = 2
        private const val MAGIC_MAX_HIT = 61
        private const val EMPOWERED_MAGIC_MAX_HIT = 72
        private const val CORRUPTION_BASE_DRAIN = 3
        private const val SHIELD_CORRUPTED_VARN = "varn.muspah_shield_corrupted"

        private const val MELEE_STILL_TICKS_VARN = "varn.muspah_melee_still_ticks"
        private const val MELEE_STILL_DAMAGE_PER_TICK = 1
        private const val MELEE_STILL_DAMAGE_CAP = 20
        private const val MELEE_STILL_PENETRATION_PER_TICK = 5
        private const val MELEE_STILL_PENETRATION_CAP = 50
        private const val MELEE_STILL_TICKS_CAP =
            MELEE_STILL_DAMAGE_CAP / MELEE_STILL_DAMAGE_PER_TICK

        private const val TELEPORT_WINDUP_TICKS = 3
        private const val TELEPORT_STEP_TICKS = 1
        private const val TELEPORT_COUNT = 19
        private val TELEPORT_ROUTE = MuspahTeleportStopsRow.all().sortedBy { it.step }
        private val TELEPORT_RETURN = TELEPORT_ROUTE[TELEPORT_COUNT % TELEPORT_ROUTE.size]
        private const val TELEPORT_DISAPPEAR_SEQ = "seq.npc_muspah_teleport_disappear_01"
        private const val TELEPORT_DISAPPEAR_SPOTANIM = "spotanim.vfx_muspah_teleport_disappear_01"
        private const val TELEPORT_APPEAR_SEQ = "seq.npc_muspah_teleport_appear_01"
        private const val TELEPORT_APPEAR_SPOTANIM = "spotanim.vfx_muspah_teleport_appear_01"

        private const val FINAL_PHASE_HP_THRESHOLD = 127
        private const val FINAL_TELEPORT_TO_WINDUP_DELAY = 2
        private const val FINAL_WINDUP_SEQ = "seq.npc_muspah_attack_explosion_01"
        private const val FINAL_WINDUP_SPOTANIM_START = "spotanim.vfx_muspah_attack_explosion_01"
        private const val FINAL_WINDUP_SPOTANIM_RELEASE = "spotanim.vfx_muspah_attack_explosion_02"
        private const val SHOCKWAVE_WINDUP_TICKS = 5
        private const val FINAL_SHOCKWAVE_RECOVER_TICKS = 3

        private const val SHOCKWAVE_SPOTANIM_OUTER = "spotanim.projectile_muspah_attack_explode_03_dark"
        private const val SHOCKWAVE_SPOTANIM_INNER = "spotanim.projectile_muspah_attack_explode_03"
        private const val SHOCKWAVE_RADIUS = 20
        private const val SHOCKWAVE_DELAY_PER_TILE = 3
        private const val SHOCKWAVE_ECHO_OFFSET = 15
        private val SHOCKWAVE_DAMAGE = 0..80

        private const val SPIKE_LOC = "loc.muspah_spike"
        private const val SPIKE_TELEGRAPH_LOC = "loc.muspah_spike_pre"

        private const val SPIKE_DEATH_CLEANUP_DELAY = 5

        private const val SPIKE_DESPAWN_SEQ = "seq.npc_muspah_spike_despawn_01"

        private const val SPIKE_WARNING_SPOTANIM = "spotanim.vfx_muspah_spike_warning_01"
        private const val SPIKE_SPAWN_SPOTANIM = "spotanim.vfx_muspah_spike_spawn_01"

        private const val SPIKE_PRE_DELAY = 2
        private const val SPIKE_SOLIDIFY_DELAY = 1

        private const val CAM_SHAKE_RADIUS = 15
        private const val CAM_SHAKE_RANDOM_X = 5
        private const val CAM_SHAKE_RANDOM_Y = 8
        private const val CAM_SHAKE_RANDOM_Z = 8
        private const val CAM_SHAKE_DURATION = 2

        private const val CLIENT_CYCLES_PER_TICK = 30
        private const val ANGLE_STEPS = 2048

        private val GROWTH_DIRECTIONS =
            listOf(Translation(1, 0), Translation(-1, 0), Translation(0, 1), Translation(0, -1))
        private val KNOCKBACK_DIRECTIONS = listOf(Translation(-1, -1), Translation(-1, 0))
        private const val SPIKE_KNOCKBACK_SEQ = "seq.agilityarena_player_spikedback"
        private const val SPIKE_HIT_DELAY = 2

        // UNVERIFIED for standing spikes: the recordings only show this pause for homing ones.
        private const val SPIKE_HIT_COOLDOWN = 3
        private val SPIKE_DAMAGE = 11..17
        private const val SPIKE_HEAL_FRACTION = 0.75

        private const val SPECIAL_HP_PRIMARY = 0.75
        private const val SPECIAL_HP_FALLBACK = 0.50
        private const val SPECIAL_COOLDOWN_BUFFER = 5

        private const val HOMING_SPIKE_SEQ = "seq.npc_muspah_attack_summon_01"
        private const val HOMING_SPIKE_LOC = "loc.muspah_spike_follow"
        private const val HOMING_SPIKE_SPAWN_SPOTANIM = "spotanim.vfx_muspah_spike_spawn_02"

        private const val SPIKE_SINK_LOC = "loc.muspah_spike_post"
        private const val SPIKE_SINK_SPOTANIM = "spotanim.vfx_muspah_spike_despawn_01"
        private const val HOMING_SPIKE_MAX = 4
        private const val HOMING_SPIKE_MOVE_INTERVAL = 2
        private const val HOMING_SPIKE_LIFETIME_TICKS = 34

        private val RANGED_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 32,
                endHeight = 25,
                startDelay = 26,
                travelTime = 34,
                angle = 5,
                progress = 244,
                stepMultiplier = 0,
            )

        private const val RANGED_ATTACK_WEIGHT = 4
        private const val MAGIC_ATTACK_WEIGHT = 1

        private const val MAGIC_PROJECTILE_WINDUP = 2
        private const val MAGIC_PROJECTILE_SPOTANIM = "spotanim.projectile_muspah_attack_magic_01"
        private const val MAGIC_IMPACT_SPOTANIM = "spotanim.impact_muspah_attack_magic_01"
        private const val MAGIC_IMPACT_HEIGHT = 124

        private val MAGIC_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 100,
                endHeight = 24,
                startDelay = 24,
                travelTime = 30,
                angle = 5,
                progress = 0,
                stepMultiplier = 0,
            )

        private const val CLOUD_DRIFT_TICKS = 13
        private val CLOUD_DAMAGE = 13..17
        private const val CLOUD_BURST_SEQ = "seq.npc_muspah_smoke_death_01"
        private const val CLOUD_BURST_SYNTH = "synth.sotn_cloud_explode_01"

        private val NEIGHBOURS =
            listOf(
                1 to 0,
                -1 to 0,
                0 to 1,
                0 to -1,
                1 to 1,
                1 to -1,
                -1 to 1,
                -1 to -1,
            )

        private const val RANGED_HIT_DELAY = 3

        private const val START_SPIKE_COUNT = 2
        private val START_SPIKES = MuspahStartSpikesRow.getRow("dbrow.muspah_start_spikes").tiles
    }
}

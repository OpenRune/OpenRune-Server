package org.rsmod.content.other.monsters.slayer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.AbilityBuilder
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.CurrentTarget
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.Ranged
import org.rsmod.api.bosses.dsl.RangedAccuracy
import org.rsmod.api.bosses.dsl.Typeless
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.WyvernIce
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.not
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.dsl.oneOf
import org.rsmod.api.bosses.dsl.roll
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.HitType
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType as EngineHitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Wyverns bite, throw ice and breathe on their target.
 *
 * UNVERIFIED: the breath should also freeze now and then; no normal-world recording shows how often.
 */
class Wyverns @Inject constructor(private val deps: BossDeps) : PluginScript() {
    override fun ScriptContext.startup() {
        deps.extensionRegistry.register(ICEBALL) { _, npc, target, _ -> throwIceball(npc, target) }
        val specs =
            listOf(
                skeletalWyverns(),
                fossilWyverns(
                    "npc.wyvern_long_tailed",
                    "npc.wyvern_taloned",
                    attackRate = 6,
                    shot = ICY_SHOT,
                ),
                fossilWyverns(
                    "npc.ancient_wyvern",
                    attackRate = 5,
                    shot = ICY_SHOT,
                    breath = "spotanim.wyvern_skeleton_travel_breath_ancient",
                ),
                fossilWyverns("npc.wyvern_spitting", attackRate = 6, shot = CYCLONE),
            )
        for (spec in specs) {
            BossCombat.register(this, spec, deps)
        }
    }

    private fun skeletalWyverns(): BossSpec =
        boss(
            "npc.skeletal_wyvern1",
            "npc.skeletal_wyvern2",
            "npc.skeletal_wyvern3",
            "npc.skeletal_wyvern4",
        ) {
            stats(attackRate = 6)
            val tail = ability("tail") { melee("seq.wyvern_skeleton_tail_swipe") }
            val bite = ability("bite") { melee("seq.wyvern_skeleton_bite") }
            val iceball =
                ability("iceball") {
                    anim("seq.wyvern_skeleton_iceball")
                    spotanim("spotanim.wyvern_skeleton_launch_iceball", delay = 1)
                    iceSounds()
                    include(external(ICEBALL))
                }
            val breath =
                ability("breath") {
                    anim("seq.wyvern_skeleton_ice_breath")
                    spotanim(BREATH, height = 45, delay = 1)
                    spotanim(BREATH_IMPACT, delay = 1, target = CurrentTarget)
                    iceSounds()
                    icyHit(delay = 2)
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(tail, weight = 45, requires = WithinMeleeRange)
                    +random(bite, weight = 37, requires = WithinMeleeRange)
                    +random(iceball, weight = 28, requires = WithinMeleeRange)
                    +random(iceball, weight = 55, requires = !WithinMeleeRange)
                    +random(breath, weight = 45, requires = WITHIN_BREATH)
                }
            }
        }

    /**
     * Fossil Island's wyverns only shoot at a target they cannot bite, and breathe at any distance.
     * UNVERIFIED: how often they breathe up close; one attack in six is the recorded share at range.
     */
    private fun fossilWyverns(
        vararg npcs: String,
        attackRate: Int,
        shot: Shot,
        breath: String = BREATH,
    ): BossSpec =
        boss(*npcs) {
            stats(attackRate = attackRate)
            val melee =
                ability("melee") {
                    include(oneOf(FOSSIL_MELEE_SEQS.map { Effect.Anim(it, 0) }))
                    hit {
                        damage(Accuracy(on = npcMaxHit()))
                        type(Melee)
                    }
                }
            val ranged =
                ability("ranged") {
                    anim(shot.seq)
                    soundTo("synth.kingicebreath")
                    projectile {
                        spotanim = shot.spotanim
                        travel = shot.travel
                        hit {
                            damage(Accuracy(on = shot.damage, kind = RangedAccuracy))
                            type(shot.type)
                            hitSound(ICE_IMPACT_SOUND)
                            missSound(ICE_IMPACT_SOUND)
                        }
                    }
                }
            val icyBreath =
                ability("breath") {
                    anim("seq.fossil_npc_wyvern_flight_fire")
                    spotanim(breath, height = 240, delay = 1)
                    spotanim(BREATH_IMPACT, delay = 61, target = CurrentTarget)
                    iceSounds()
                    icyHit(delay = 3)
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 5, requires = WithinMeleeRange)
                    +random(ranged, weight = 5, requires = !WithinMeleeRange)
                    +random(icyBreath, weight = 1)
                }
            }
        }

    private fun AbilityBuilder.melee(seq: String) {
        anim(seq)
        hit {
            damage(Accuracy(on = npcMaxHit()))
            type(Melee)
        }
    }

    private fun AbilityBuilder.iceSounds() {
        soundTo("synth.kingicebreath")
        soundTo(ICE_IMPACT_SOUND)
    }

    private fun AbilityBuilder.icyHit(delay: Int) {
        hit {
            damage(BREATH_DAMAGE)
            type(WyvernIce)
            this.delay = delay
            resolveOnImpact()
        }
    }

    /** The iceball's flight time counts whole ticks, one more for every three tiles. */
    private fun throwIceball(npc: Npc, target: Player) {
        val flight = ((1 + npc.distanceTo(target)) / 3).coerceAtMost(ICEBALL_FLIGHTS.lastIndex)
        val travel =
            ServerCacheManager.getProjectile(ICEBALL_FLIGHTS[flight])
                ?: error("Projectile not found: ${ICEBALL_FLIGHTS[flight]}")
        val graphic = SpotanimType(ICEBALL_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.projAnimSourced(npc, target, graphic, travel)
        val landed = deps.accuracy.rollRangedAccuracy(npc, target, deps.random)
        val damage = if (landed) deps.random.of(deps.maxHit.getRangedMaxHit(npc, target) + 1) else 0
        val landingTicks = flight + 2
        target.finishNpcHit(
            npc,
            landingTicks + 1,
            EngineHitType.Ranged,
            damage,
            deps.playerHitModifier,
            defendAnimDelay = landingTicks * CLIENT_CYCLES_PER_TICK,
        )
    }

    private class Shot(
        val seq: String,
        val spotanim: String,
        val travel: String,
        val damage: DamageExpr,
        val type: HitType,
    )

    private companion object {
        const val ICEBALL = "skeletal_wyvern.iceball"
        const val ICEBALL_SPOTANIM = "spotanim.wyvern_skeleton_travel_iceball"
        const val ICE_IMPACT_SOUND = "synth.ice_burst_impact"
        const val BREATH = "spotanim.wyvern_skeleton_travel_breath"
        const val BREATH_IMPACT = "spotanim.wyvern_skeleton_impact_breath"
        const val CLIENT_CYCLES_PER_TICK = 30

        // UNVERIFIED: the wiki's highest known hit for each wyvern lies between 44 and 55.
        val BREATH_DAMAGE = (0..55).roll()

        val ICEBALL_FLIGHTS =
            listOf(
                "projanim.skeletal_wyvern_iceball_1",
                "projanim.skeletal_wyvern_iceball_2",
                "projanim.skeletal_wyvern_iceball_3",
            )

        val FOSSIL_MELEE_SEQS =
            listOf(
                "seq.fossil_npc_wyvern_flight_claw",
                "seq.fossil_npc_wyvern_flight_tail",
                "seq.fossil_npc_wyvern_flight_bite",
            )

        /** Ignores protection prayers. */
        val ICY_SHOT =
            Shot(
                "seq.fossil_npc_wyvern_flight_fire",
                ICEBALL_SPOTANIM,
                "projanim.wyvern_iceball",
                npcMaxHit(stats = Ranged),
                Typeless,
            )

        val CYCLONE =
            Shot(
                "seq.fossil_npc_wyvern_flight_breath",
                "spotanim.wyvern_cyclone_loop",
                "projanim.wyvern_cyclone",
                (0..8).roll(),
                Ranged,
            )

        val WITHIN_BREATH =
            Condition.Custom { npc, target -> target != null && npc.isWithinDistance(target, 4) }
    }
}

package org.rsmod.content.other.monsters.casters

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.AbilityBuilder
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.Magic
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.TargetPraying
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.not
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.stat.statDrain
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.proj.ProjAnim
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Druids, monks and skeletons that mix spells with their melee attacks. */
class HumanoidCasters @Inject constructor(private val deps: BossDeps) : PluginScript() {
    override fun ScriptContext.startup() {
        val extensions = deps.extensionRegistry
        extensions.register(SNARE) { _, npc, target, _ -> snare(npc, target) }
        extensions.register(WEAKEN) { _, npc, target, _ -> weaken(npc, target) }
        extensions.register(ZAP) { _, npc, target, params -> zap(npc, target, params as Int) }
        val specs =
            listOf(
                chaosDruid(),
                undeadDruid(),
                skeletonMage(),
                monkOfZamorak("npc.chaos_temple_monk2", zapMax = 5),
                monkOfZamorak("npc.chaos_temple_monk1", zapMax = 10),
            )
        for (spec in specs) {
            BossCombat.register(this, spec, deps)
        }
    }

    private fun chaosDruid(): BossSpec =
        boss("npc.chaos_druid") {
            stats(attackRate = 4)
            val punch =
                ability("melee") {
                    soundTo("synth.unarmed_punch")
                    strike("seq.human_unarmedpunch")
                }
            val snare =
                ability("snare") {
                    anim("seq.human_castentangle")
                    spotanim("spotanim.entangle_casting", height = CAST_HEIGHT)
                    include(external(SNARE))
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(punch, weight = 7, requires = WithinMeleeRange)
                    +random(snare, weight = 3)
                }
            }
        }

    /** UNVERIFIED: how often they swing up close; every recorded attack was a spell. */
    private fun undeadDruid(): BossSpec =
        boss("npc.hosdun_druid") {
            stats(attackRate = 4)
            val swing = ability("melee") { strike("seq.zombie_update_attack_weapon") }
            val wave =
                ability("magic") {
                    anim("seq.zombie_update_attack_weapon")
                    spotanim("spotanim.hosdun_druid_casting", height = CAST_HEIGHT)
                    projectile {
                        spotanim = "spotanim.hosdun_druid_wave_travel"
                        travel = "projanim.hosdun_druid_wave"
                        hit {
                            damage(Accuracy(on = npcMaxHit()))
                            type(Magic)
                            spotanim("spotanim.hosdun_druid_wave_impact", height = IMPACT_HEIGHT)
                            missSpotanim(SPLASH)
                            hitSound("synth.earthwave_hit")
                            missSound("synth.spellfail")
                        }
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(swing, weight = 1, requires = WithinMeleeRange)
                    +random(wave, weight = 2)
                }
            }
        }

    /** They swing at whoever they can reach, unless a prayer blocks it. */
    private fun skeletonMage(): BossSpec =
        boss("npc.lotr_mage_skeleton") {
            stats(attackRate = 4)
            val swing =
                ability("melee") {
                    soundTo("synth.armed_skeleton")
                    strike("seq.skeleton_update_attack_sword")
                }
            val bolt =
                ability("magic") {
                    anim(SKELETON_CAST_SEQ)
                    spotanim("spotanim.skeleton_earthstrike_spotanim", height = CAST_HEIGHT)
                    projectile {
                        spotanim = "spotanim.earthbolt_travel"
                        travel = "projanim.skeleton_bolt"
                        hit {
                            damage(Accuracy(on = npcMaxHit()))
                            type(Magic)
                            spotanim("spotanim.earthbolt_impact", height = IMPACT_HEIGHT)
                            missSpotanim(SPLASH)
                        }
                    }
                }
            val weaken =
                ability("weaken") {
                    anim(SKELETON_CAST_SEQ)
                    spotanim("spotanim.skeleton_weaken_casting", height = CAST_HEIGHT)
                    include(external(WEAKEN))
                }
            val canSwing = WithinMeleeRange and !TargetPraying(Melee)
            phase("combat") {
                weightedSelectorRandom {
                    +random(swing, weight = 1, requires = canSwing)
                    +random(bolt, weight = 4, requires = !canSwing)
                    +random(weaken, weight = 1, requires = !canSwing)
                }
            }
        }

    private fun monkOfZamorak(npc: String, zapMax: Int): BossSpec =
        boss(npc) {
            stats(attackRate = 4)
            val punch =
                ability("melee") {
                    soundTo("synth.unarmed_punch")
                    strike("seq.human_unarmedpunch")
                }
            val zap =
                ability("zap") {
                    anim("seq.human_castzap")
                    spotanim("spotanim.zap", height = ZAP_HEIGHT)
                    include(external(ZAP, zapMax))
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(punch, weight = 3)
                    +random(zap, weight = 1)
                }
            }
        }

    private fun AbilityBuilder.strike(seq: String) {
        anim(seq)
        hit {
            damage(Accuracy(on = npcMaxHit()))
            type(Melee)
        }
    }

    /** Halts the target, who can simply walk on, and drains their Attack if it is still whole. */
    private fun snare(npc: Npc, target: Player) {
        val spell = SpellFlight("spotanim.entangle_travel", "projanim.druid_snare", "spotanim.bind_impact")
        if (castCurse(npc, target, spell) == null) return
        target.routeDestination.clear()
        if (target.stat("stat.attack") >= target.statBase("stat.attack")) {
            target.statDrain("stat.attack", constant = 1, percent = 5)
            target.mes("You feel weakened.")
        }
        deps.worldQueues.add(SNARE_FADE_TICKS) {
            if (!target.isValidTarget()) return@add
            target.mes("<col=ef1020>The holding effect is beginning to fade.</col>")
            target.soundSynth("synth.bell1")
        }
    }

    private fun weaken(npc: Npc, target: Player) {
        val spell = SpellFlight("spotanim.weaken_travel", "projanim.skeleton_weaken", "spotanim.weaken_impact")
        val flight = castCurse(npc, target, spell) ?: return
        deps.worldQueues.add(flight.serverCycles - 1) {
            if (target.isValidTarget()) target.statDrain("stat.strength", constant = 0, percent = 5)
        }
    }

    /** Sends the spell on its way and returns its flight, or null when it fails. */
    private fun castCurse(npc: Npc, target: Player, spell: SpellFlight): ProjAnim? {
        val graphic = SpotanimType(spell.travel.asRSCM(RSCMType.SPOTANIM))
        val type = ServerCacheManager.getProjectile(spell.projectile) ?: error("Missing ${spell.projectile}")
        val flight = deps.worldRepo.projAnimSourced(npc, target, graphic, type)
        val landed = deps.accuracy.rollMagicAccuracy(npc, target, deps.random)
        target.queueCombatRetaliate(npc)
        target.spotanim(
            if (landed) spell.impact else SPLASH,
            delay = flight.clientCycles,
            height = IMPACT_HEIGHT,
        )
        return flight.takeIf { landed }
    }

    /** Recorded zaps that failed showed nothing at all: no splash and no hitsplat. */
    private fun zap(npc: Npc, target: Player, maxHit: Int) {
        target.queueCombatRetaliate(npc)
        if (!deps.accuracy.rollMagicAccuracy(npc, target, deps.random)) return
        val damage = deps.random.of(maxHit + 1)
        target.finishNpcHit(npc, 1, HitType.Magic, damage, deps.playerHitModifier)
    }

    private class SpellFlight(val travel: String, val projectile: String, val impact: String)

    private companion object {
        const val SNARE = "chaos_druid.snare"
        const val WEAKEN = "skeleton_mage.weaken"
        const val ZAP = "monk_of_zamorak.zap"
        const val SKELETON_CAST_SEQ = "seq.skeleton_update_mage_casting"
        const val SPLASH = "spotanim.failedspell_impact"
        const val CAST_HEIGHT = 92
        const val ZAP_HEIGHT = 100
        const val IMPACT_HEIGHT = 124
        const val SNARE_FADE_TICKS = 6
    }
}

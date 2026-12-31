package org.rsmod.content.other.monsters.slayer

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.AbilityBuilder
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.HitBuilder
import org.rsmod.api.bosses.dsl.MagicalMelee
import org.rsmod.api.bosses.dsl.MagicalRanged
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.Ranged
import org.rsmod.api.bosses.dsl.RangedMelee
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.not
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.dsl.oneOf
import org.rsmod.api.bosses.dsl.roll
import org.rsmod.api.bosses.dsl.soundTo
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statSub
import org.rsmod.game.entity.Player
import org.rsmod.game.type.getOrNull
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Monsters that strike what they can reach and spit at the rest, some of them at both. */
class SpittingMonsters @Inject constructor(private val deps: BossDeps) : PluginScript() {
    override fun ScriptContext.startup() {
        deps.extensionRegistry.register(BURN_EYES) { _, _, target, _ -> burnEyes(target) }
        val specs =
            listOf(lizardmen(), corruptLizardman(), sourhogs(), zygomites(), terrorbirds())
        for (spec in specs) {
            BossCombat.register(this, spec, deps)
        }
    }

    /** Their spit is as strong as their claws, whatever their ranged level says. */
    private fun lizardmen(): BossSpec =
        boss(
            "npc.zeah_lizardman_1_vn",
            "npc.zeah_lizardman_1_vp",
            "npc.zeah_lizardman_2_vn",
            "npc.zeah_lizardman_2_vp",
            "npc.zeah_lizardman_3_vn",
            "npc.zeah_lizardman_3_vp",
            "npc.molch_lizardman_1",
            "npc.molch_lizardbrute_1",
        ) {
            stats(attackRate = 4)
            val claw = ability("melee") { strike("seq.shay_lizard_warrior_attack_melee") }
            val spit =
                ability("ranged") {
                    anim("seq.shay_lizard_warrior_attack_ranged")
                    projectile {
                        spotanim = "spotanim.lizardman_spit"
                        travel = "projanim.lizardman_spit"
                        hit {
                            damage(Accuracy(on = npcMaxHit(stats = Melee), kind = RangedMelee))
                            type(Ranged)
                        }
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(claw, weight = 1, requires = WithinMeleeRange)
                    +random(spit, weight = 2)
                }
            }
        }

    // UNVERIFIED: how often its spit poisons.
    private fun corruptLizardman(): BossSpec =
        boss("npc.shayzienquest_lizardman_boss") {
            stats(attackRate = 4)
            val claw = ability("melee") { strike("seq.shay_lizard_warrior_attack_melee") }
            val spit =
                ability("ranged") {
                    anim("seq.shay_lizard_warrior_attack_ranged")
                    sound("synth.creeper_spit")
                    projectile {
                        spotanim = "spotanim.lizardman_spit"
                        travel = "projanim.lizardman_spit"
                        hit {
                            damage(Accuracy(on = npcMaxHit()))
                            type(Ranged)
                            onHit(Effect.Poison(damage = 3, chance = 1, outOf = 4))
                        }
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(claw, weight = 1, requires = WithinMeleeRange)
                    +random(spit, weight = 2)
                }
            }
        }

    private fun sourhogs(): BossSpec =
        boss("npc.sourhog") {
            stats(attackRate = 5)
            val gore =
                ability("melee") {
                    soundTo("synth.sourhog_attack_melee")
                    strike("seq.sourhog_attack_melee")
                }
            val spit =
                ability("ranged") {
                    spit {
                        damage(Accuracy(on = npcMaxHit()))
                        type(Ranged)
                        spotanim(SOURHOG_IMPACT, height = 20)
                    }
                }
            val blindingSpit =
                ability("blinding_ranged") {
                    spit {
                        damage((20..30).roll())
                        type(Ranged)
                        spotanim(SOURHOG_IMPACT, height = 20)
                        onHit(external(BURN_EYES))
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(gore, weight = 3, requires = WithinMeleeRange)
                    +random(spit, weight = 2, requires = EYES_COVERED)
                    +random(blindingSpit, weight = 2, requires = !EYES_COVERED)
                }
            }
        }

    private fun AbilityBuilder.spit(landing: HitBuilder.() -> Unit) {
        anim("seq.sourhog_attack_ranged")
        soundTo("synth.sourhog_attack_ranged", delay = 57)
        projectile {
            spotanim = "spotanim.sourhog_spit_travel"
            travel = "projanim.sourhog_spit"
            hit(landing)
        }
    }

    private fun burnEyes(target: Player) {
        target.say("Argh! My eyes!")
        for (stat in listOf("stat.attack", "stat.defence")) {
            target.statSub(stat, target.stat(stat) * EYE_DRAIN_PERCENT / 100, 0)
        }
    }

    /** Both of their attacks are judged by magic defence. */
    private fun zygomites(): BossSpec =
        boss(
            "npc.slayer_mutated_zygomite_adolescent",
            "npc.slayer_mutated_zygomite_adult",
            "npc.fossil_zygomite",
        ) {
            stats(attackRate = 4)
            val headbutt =
                ability("melee") {
                    anim("seq.zygomite_attack")
                    soundTo("synth.unarmed_punch")
                    hit {
                        damage(Accuracy(on = npcMaxHit(), kind = MagicalMelee))
                        type(Melee)
                    }
                }
            val spores =
                ability("ranged") {
                    anim("seq.zygomite_attack")
                    soundTo("synth.zygo_spore_cast_and_fire")
                    projectile {
                        spotanim = "spotanim.slayer_zygomite_spores_spotanim"
                        travel = "projanim.zygomite_spores"
                        hit {
                            damage(Accuracy(on = npcMaxHit(), kind = MagicalRanged))
                            type(Ranged)
                            hitSound("synth.zygo_spore_impact")
                        }
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(headbutt, weight = 3, requires = WithinMeleeRange)
                    +random(spores, weight = 4)
                }
            }
        }

    private fun terrorbirds(): BossSpec =
        boss(
            "npc.pog_mutated_terrorbird_1",
            "npc.pog_mutated_terrorbird_2",
            "npc.pog_mutated_terrorbird_3",
            "npc.pog_mutated_terrorbird_4",
            "npc.pog_mutated_terrorbird_5",
            "npc.pog_mutated_terrorbird_6",
            "npc.pog_mutated_terrorbird_7",
            "npc.pog_mutated_terrorbird_8",
            "npc.superior_warped_terrorbird",
        ) {
            stats(attackRate = 4)
            val peck =
                ability("melee") {
                    soundTo("synth.pog_mutated_terror_bird_attack")
                    strike("seq.pog_mutant_terror_bird_attack")
                }
            val spit =
                ability("ranged") {
                    anim("seq.pog_mutant_terror_bird_projectile_attack")
                    include(
                        oneOf(
                            Effect.SoundTo("synth.pog_terror_ranged_attack0"),
                            Effect.SoundTo("synth.pog_terror_ranged_attack1"),
                            Effect.SoundTo("synth.pog_terror_ranged_attack2"),
                        ),
                    )
                    projectile {
                        spotanim = "spotanim.pog_terror_bird_proj_anim"
                        travel = "projanim.terrorbird_spit"
                        hit {
                            damage(Accuracy(on = npcMaxHit()))
                            type(Ranged)
                        }
                    }
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(peck, weight = 1, requires = WithinMeleeRange)
                    +random(spit, weight = 1, requires = !WithinMeleeRange)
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

    private companion object {
        const val BURN_EYES = "sourhog.burn_eyes"
        const val EYE_DRAIN_PERCENT = 90
        const val SOURHOG_IMPACT = "spotanim.sourhog_spit_impact"

        val EYES_COVERED =
            Condition.Custom { _, target ->
                target != null &&
                    target.worn.any { obj ->
                        getOrNull(obj)?.let {
                            it.gameval == "obj.slayer_reinforced_goggles" ||
                                it.isContentType("content.slayer_helmet")
                        } == true
                    }
            }
    }
}

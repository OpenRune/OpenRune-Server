package org.rsmod.content.minigames.fightcaves

import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.game.entity.Npc

internal object FightCaveSpecs {
    const val MEJKOT_HEAL_HANDLER = "fightcaves.mejkot_heal"

    val tokXil: BossSpec =
        boss(FightCaveNpc.TOK_XIL.gameval, FightCaveNpc.TOK_XIL_ALT.gameval) {
            stats(attackRate = 4)
            val melee =
                ability(
                    "melee",
                    sequence(
                        anim("seq.magmaquris_punch"),
                        soundTo("synth.magmaquiris_attack"),
                        hit {
                            damage(Accuracy(Roll(0..13), meleeAttackType = MeleeAttackType.Crush))
                            type(Melee)
                        },
                    ),
                )
            val ranged =
                ability(
                    "ranged",
                    sequence(
                        anim("seq.magmaquris_spine_attack"),
                        soundTo("synth.magmaquiris_spines", delay = 15),
                        projectile(
                            spotanim = "spotanim.tzhaar_spine_attack",
                            travel = "projanim.tzhaar_fightcave_xil_spine",
                            hit = hit {
                                damage(Accuracy(Roll(0..14)))
                                type(Ranged)
                            },
                        ),
                    ),
                )
            phase("combat") {
                weightedSelectorRandom {
                    +random(ranged, weight = 1)
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                }
            }
        }

    fun ytMejKot(canHeal: (Npc) -> Boolean): BossSpec =
        boss(FightCaveNpc.YT_MEJKOT.gameval, FightCaveNpc.YT_MEJKOT_ALT.gameval) {
            stats(attackRate = 4)
            val melee =
                ability(
                    "melee",
                    sequence(
                        anim("seq.lizard_cleric_attack"),
                        soundTo("synth.lizard_cleric_attack"),
                        hit {
                            damage(Accuracy(Roll(0..25), meleeAttackType = MeleeAttackType.Crush))
                            type(Melee)
                        },
                    ),
                )
            val heal =
                ability(
                    "heal",
                    sequence(anim(FightCaves.HEAL_SEQ), external(MEJKOT_HEAL_HANDLER)),
                )
            phase("combat") {
                weightedSelectorRandom { +random(melee, weight = 1, requires = WithinMeleeRange) }
                forceWhen(WithinMeleeRange and Condition.Custom { npc, _ -> canHeal(npc) }, heal)
            }
        }

    val ketZek: BossSpec =
        boss(FightCaveNpc.KET_ZEK.gameval, FightCaveNpc.KET_ZEK_ALT.gameval) {
            stats(attackRate = 4)
            val melee =
                ability(
                    "melee",
                    sequence(
                        anim("seq.igniferum_attack"),
                        soundTo("synth.magmaquiris_attack"),
                        hit {
                            damage(Accuracy(Roll(0..55), meleeAttackType = MeleeAttackType.Stab))
                            type(Melee)
                        },
                    ),
                )
            val magic =
                ability(
                    "magic",
                    sequence(
                        anim("seq.igniferum_ranged"),
                        soundTo("synth.magmaquiris_attack"),
                        projectile(
                            spotanim = "spotanim.tzhaar_fire_launch_travel",
                            travel = "projanim.tzhaar_fightcave_ketzek_fire",
                            hit = hit {
                                damage(Accuracy(Roll(0..49)))
                                type(Magic)
                                spotanim("spotanim.tzhaar_fire_launch_impact")
                            },
                        ),
                    ),
                )
            phase("combat") {
                weightedSelectorRandom {
                    +random(magic, weight = 1)
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                }
            }
        }

    val jad: BossSpec =
        boss(FightCaveNpc.TZTOK_JAD.gameval) {
            stats(attackRate = 8)
            val magic =
                ability(
                    "magic",
                    sequence(
                        anim("seq.lordmagmus_fire"),
                        soundTo("synth.firebreath"),
                        wait(3),
                        spotanim("spotanim.tzhaar_fire_spit_launch", height = 512),
                        soundTo("synth.firewave_cast_and_fire"),
                        projectile(
                            spotanim = "spotanim.tzhaar_fire_spit_travel",
                            travel = "projanim.tzhaar_fightcave_jad_spit",
                            hit = hit {
                                damage(Accuracy(Roll(0..95)))
                                type(Magic)
                                spotanim("spotanim.firewave_impact")
                                impactSound("synth.firewave_hit")
                            },
                            resolveOnImpact = true,
                        ),
                        projectile(
                            spotanim = "spotanim.tzhaar_fire_spit_follow_travel",
                            travel = "projanim.tzhaar_fightcave_jad_spit_follow",
                        ),
                        projectile(
                            spotanim = "spotanim.tzhaar_fire_spit_end_travel",
                            travel = "projanim.tzhaar_fightcave_jad_spit_end",
                        ),
                    ),
                )
            // Rolled one tick after the rock appears so a prayer switched on that tick still counts.
            val ranged =
                ability(
                    "ranged",
                    sequence(
                        anim("seq.lordmagmus_smash"),
                        wait(3),
                        mapSpotanim("spotanim.tzhaar_rock_smash", at = CurrentTargetTile, height = 92),
                        soundTo("synth.firewave_hit"),
                        wait(1),
                        hit {
                            damage(Accuracy(Roll(0..97)))
                            type(Ranged)
                            delay = 2
                            spotanim("spotanim.firewave_impact", delay = 30)
                        },
                    ),
                )
            val melee =
                ability(
                    "melee",
                    sequence(
                        anim("seq.lordmagmus_attack"),
                        soundTo("synth.dragon_attack"),
                        hit {
                            damage(Accuracy(Roll(0..97), meleeAttackType = MeleeAttackType.Stab))
                            type(Melee)
                        },
                    ),
                    attackDelay = 4,
                )
            phase("combat") {
                weightedSelectorRandom {
                    +random(magic, weight = 1)
                    +random(ranged, weight = 1)
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                }
            }
        }
}

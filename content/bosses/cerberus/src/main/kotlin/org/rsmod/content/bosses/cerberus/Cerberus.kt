package org.rsmod.content.bosses.cerberus

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.plugin.scripts.ScriptContext

class Cerberus
@Inject
constructor(
    deps: BossDeps,
    private val lava: CerberusLava,
    private val souls: CerberusSouls,
    private val lair: CerberusLair,
) : BossPluginScript(deps) {

    private val targetInChamber: Condition =
        Condition.Custom { npc, target ->
            target != null && CerberusRoom.inChamber(npc.spawnCoords, target.coords)
        }

    private val fireballLanding = soundTo("synth.firewave_hit")

    private val tripleOpening =
        whenever(
            varnIs(ATTACKS, 1),
            nextAttackIn(TRIPLE_LENGTH),
            sequence(nextAttackIn(TRIPLE_LENGTH + 1), wait(1)),
        )

    override val spec =
        boss(SITTING_NPC, ATTACKING_NPC, RESETTING_NPC) {
            stats(attackRate = ATTACK_RATE)

            val bite =
                ability("bite") {
                    anim("seq.cerberus_bite")
                    hit {
                        damage(Accuracy(Roll(0..MAX_HIT), meleeAttackType = MeleeAttackType.Stab))
                        type(Melee)
                    }
                }
            val fireball =
                ability("fireball") {
                    soundTo("synth.firewave_cast_and_fire")
                    projectile {
                        spotanim = "spotanim.hh_hellfire_burst"
                        config = flight(startDelay = 60)
                        from = mouth(CerberusHead.Left)
                        hit {
                            damage(Accuracy(Roll(0..MAX_HIT)))
                            type(Magic)
                            spotanim("spotanim.hh_hellfire_hit")
                            missSpotanim("spotanim.hh_hellfire_hit")
                            onHit(fireballLanding, evenOnMiss = true)
                        }
                    }
                }
            val boneBall =
                ability("bone_ball") {
                    anim("seq.cerberus_attack_range")
                    projectile {
                        spotanim = "spotanim.hh_bone_ball_spin"
                        config = flight(startDelay = 30)
                        from = mouth(CerberusHead.Right)
                        hit {
                            damage(Accuracy(Roll(0..MAX_HIT)))
                            type(Ranged)
                            spotanim("spotanim.hh_bone_ball_burst", height = 5)
                            missSpotanim("spotanim.hh_bone_ball_burst")
                        }
                    }
                }

            val ordinary =
                choose(
                    weightedRandom {
                        +random(bite, weight = 1, requires = WithinMeleeRange)
                        +random(fireball, weight = 1)
                        +random(boneBall, weight = 1)
                    },
                    listOf(bite, fireball, boneBall).associate { it.name to run(it) },
                )
            val countAttack = addVarn(ATTACKS, 1)

            val attack =
                ability("attack") {
                    include(countAttack)
                    include(ordinary)
                }
            val triple =
                ability("triple") {
                    include(countAttack)
                    include(tripleOpening)
                    run(fireball)
                    wait(TRIPLE_GAP)
                    include(ifInChamber(boneBall))
                    wait(TRIPLE_GAP)
                    include(ifInChamber(bite))
                }
            val summonSouls = ability("souls", sequence(countAttack, special(SOULS_HANDLER, ordinary)))
            val spitLava = ability("lava", sequence(countAttack, special(LAVA_HANDLER, ordinary)))

            phase(PHASE_SITTING, lockMovement = true) {}
            phase(PHASE_FIGHTING, transmog = ATTACKING_NPC) {
                forceWhen(attackIsDue(TRIPLE_EVERY, offset = 1), triple)
                forceWhen(attackIsDue(SOULS_EVERY) and HpBelow(SOULS_HP), summonSouls)
                forceWhen(attackIsDue(LAVA_EVERY) and HpBelow(LAVA_HP), spitLava)
                rotationSelector { +then(attack) }
            }
            phase(PHASE_RETURNING, transmog = RESETTING_NPC) {}
        }

    private fun ifInChamber(ability: AbilityRef): Effect = whenever(targetInChamber, run(ability))

    private fun special(handler: String, ordinary: Effect) =
        whenever(
            chance(1, SPECIAL_SKIP_ODDS),
            ordinary,
            sequence(external(handler), nextAttackIn(SPECIAL_RECOVERY)),
        )

    private fun attackIsDue(every: Int, offset: Int = 0): Condition =
        Condition.Custom { npc, _ -> (npc.vars[ATTACKS] + 1 - offset) % every == 0 }

    private fun mouth(head: CerberusHead) =
        customTile { npc, target -> head.tile(npc.cerberusCentre, target.coords) }

    private fun flight(startDelay: Int) =
        ProjectileConfig(
            startHeight = 64,
            endHeight = 31,
            startDelay = startDelay,
            travelTime = 0,
            angle = 16,
            progress = 32,
            stepMultiplier = 30,
        )

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        deps.extensionRegistry.register(LAVA_HANDLER) { ctx -> lava.spit(ctx.npc, ctx.target) }
        deps.extensionRegistry.register(SOULS_HANDLER) { ctx -> souls.summon(ctx.npc, ctx.target) }
        lair.register(this, spec)
    }

    internal companion object {
        const val SITTING_NPC = "npc.cerberus_sitting"
        const val ATTACKING_NPC = "npc.cerberus_attacking"
        const val RESETTING_NPC = "npc.cerberus_resetting"

        const val PHASE_SITTING = "sitting"
        const val PHASE_FIGHTING = "fighting"
        const val PHASE_RETURNING = "returning"

        private const val ATTACKS = "varn.cerberus_attacks"
        private const val LAVA_HANDLER = "cerberus.lava"
        private const val SOULS_HANDLER = "cerberus.souls"

        private const val MAX_HIT = 23
        private const val ATTACK_RATE = 6
        private const val SPECIAL_RECOVERY = 8
        private const val SPECIAL_SKIP_ODDS = 10

        private const val TRIPLE_EVERY = 10
        private const val TRIPLE_GAP = 3
        private const val TRIPLE_LENGTH = TRIPLE_GAP * 2 + ATTACK_RATE

        private const val SOULS_EVERY = 7
        private const val SOULS_HP = 400.0 / 600
        private const val LAVA_EVERY = 5
        private const val LAVA_HP = 200.0 / 600
    }
}

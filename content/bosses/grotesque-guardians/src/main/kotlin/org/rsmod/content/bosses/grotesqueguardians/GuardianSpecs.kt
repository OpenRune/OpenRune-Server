package org.rsmod.content.bosses.grotesqueguardians

import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig

internal object GuardianExternals {
    const val BLAST = "grotesque_guardians.blast"
    const val STONE_BALL = "grotesque_guardians.stone_ball"
    const val PRISON = "grotesque_guardians.prison"
}

internal const val BLAST_VARN = "varn.gargboss_attacks_to_blast"
internal const val PRISON_VARN = "varn.gargboss_attacks_to_prison"
internal const val STYLE_VARN = "varn.gargboss_ranged_style"

internal const val ENRAGED_SLASH = "enraged_slash"
internal const val ENRAGED_ORBS = "enraged_orbs"

internal const val ATTACKS_BEFORE_FIRST_BLAST = 1
internal const val ATTACKS_BETWEEN_BLASTS = 7
internal const val BLAST_STRIKE_TICKS = 4

// UNVERIFIED: no recorded fight lasts long enough for a second prison.
internal const val ATTACKS_BETWEEN_PRISONS = 10

private const val ATTACK_RATE = 6
private const val BLAST_RECOVERY = 12
private const val PRISON_RECOVERY = 16

/** One tick behind the swing; a delay of 1 would land along with it. */
private const val MELEE_HIT_DELAY = 2

private const val DUSK_MELEE_MAX = 15
private const val TRAMPLE_MAX = 40
private const val DAWN_RANGED_MAX = 9
private const val DAWN_KICK_MAX = 15
private const val ENRAGED_MELEE_MAX = 26
private const val ENRAGED_RANGED_MAX = 15
private const val FIRST_ORB_DAMAGE = ENRAGED_RANGED_MAX * 60 / 100

private const val PRAYED_MELEE_PENETRATION = 20
private const val PRAYED_ENRAGED_RANGED_PENETRATION = 45
private const val PRAYED_FIRST_ORB_PENETRATION = 50

private const val ORB = "spotanim.gargboss_standard_ranged_projectile"

/** Both guardians throw their orbs in pairs, the second one a tick behind the first. */
private fun orbFlight(startDelay: Int, travelTime: Int) =
    ProjectileConfig(
        startHeight = 50,
        endHeight = 31,
        startDelay = startDelay,
        travelTime = travelTime,
        angle = 0,
        progress = 0,
        stepMultiplier = 5,
    )

private fun orb(startDelay: Int, travelTime: Int, max: DamageExpr, penetration: Int): Effect =
    projectile(
        spotanim = ORB,
        config = orbFlight(startDelay, travelTime),
        resolveOnImpact = true,
        hit =
            hit {
                damage(Accuracy(max))
                type(Ranged)
                penetration(penetration)
            },
    )

private fun orbs(
    travelTime: Int,
    first: DamageExpr,
    second: DamageExpr,
    firstPen: Int,
    secondPen: Int,
): Effect =
    parallel(orb(30, travelTime, first, firstPen), orb(60, travelTime, second, secondPen))

private fun claw(seq: String, max: Int): Effect =
    sequence(soundTo("synth.gargoyle_attack"), melee(seq, max))

private fun melee(seq: String, max: Int): Effect =
    sequence(
        anim(seq),
        hit {
            delay = MELEE_HIT_DELAY
            damage(Accuracy(Roll(0..max), meleeAttackType = MeleeAttackType.Slash))
            type(Melee)
            penetration(PRAYED_MELEE_PENETRATION)
        },
    )

private val standingUnderneath =
    Condition.Custom { npc, target ->
        target != null &&
            target.coords.x - npc.coords.x in 0 until npc.size &&
            target.coords.z - npc.coords.z in 0 until npc.size
    }

// UNVERIFIED: that a trample replaces an attack, and what it looks like.
private val trampleEffect: Effect =
    hit {
        damage(Roll(0..TRAMPLE_MAX))
        type(Typeless)
    }

internal val duskSpec: BossSpec =
    boss(*DuskForms.ALL.toTypedArray()) {
        stats(attackRate = ATTACK_RATE)

        val shieldedSlash =
            ability("shielded_slash", claw("seq.gg_dusk_attack_slash_defensive", DUSK_MELEE_MAX))
        val trample = ability("trample", trampleEffect)

        val countdown = addVarn(BLAST_VARN, -1)
        val openSlash =
            ability(
                "slash",
                sequence(claw("seq.gg_dusk_attack_slash", DUSK_MELEE_MAX), countdown),
            )
        val openSweep =
            ability(
                "sweep",
                sequence(claw("seq.gg_dusk_attack_sweep", DUSK_MELEE_MAX), countdown),
            )
        val walkAgain = after(BLAST_MOVE_LOCK_TICKS, unlockMovement())
        val blast =
            ability("blast") {
                attackDelay = BLAST_RECOVERY
                setVarn(BLAST_VARN, ATTACKS_BETWEEN_BLASTS)
                lockMovement()
                anim("seq.gg_dusk_attack_forcefield")
                include(after(BLAST_STRIKE_TICKS, external(GuardianExternals.BLAST)))
                include(walkAgain)
            }

        val prisonCountdown = addVarn(PRISON_VARN, -1)
        val enragedSlash =
            ability(
                ENRAGED_SLASH,
                sequence(
                    setVarn(STYLE_VARN, 0),
                    claw("seq.gg_dusk_enrage_attack_slash", ENRAGED_MELEE_MAX),
                    prisonCountdown,
                ),
            )
        val enragedOrbs =
            ability(
                ENRAGED_ORBS,
                sequence(
                    setVarn(STYLE_VARN, 1),
                    anim("seq.gg_dusk_enrage_attack_ranged"),
                    orbs(
                        travelTime = DUSK_ORB_TRAVEL,
                        first = Fixed(FIRST_ORB_DAMAGE),
                        second = rerolled(ENRAGED_RANGED_MAX),
                        firstPen = PRAYED_FIRST_ORB_PENETRATION,
                        secondPen = PRAYED_ENRAGED_RANGED_PENETRATION,
                    ),
                    prisonCountdown,
                ),
            )
        val prison =
            ability("prison") {
                attackDelay = PRISON_RECOVERY
                setVarn(PRISON_VARN, ATTACKS_BETWEEN_PRISONS)
                include(external(GuardianExternals.PRISON))
            }

        phase(DuskPhases.SHIELDED, attackRate = ATTACK_RATE) {
            weightedSelectorRandom { +random(shieldedSlash, weight = 1) }
        }
        phase(DuskPhases.EXPOSED, transmog = DuskForms.EXPOSED, attackRate = ATTACK_RATE) {
            forceWhen(standingUnderneath, trample)
            forceWhen(varnIs(BLAST_VARN, 0), blast)
            // UNVERIFIED: the split; recorded fights show 163 slashes to 65 sweeps.
            weightedSelectorRandom {
                +random(openSlash, weight = 5)
                +random(openSweep, weight = 2)
            }
        }
        phase(DuskPhases.FLYING, transmog = DuskForms.FLYING, lockMovement = true) {
            weightedSelectorRandom {}
        }
        phase(
            DuskPhases.SHIELDED_AGAIN,
            transmog = DuskForms.SHIELDED_AGAIN,
            attackRate = ATTACK_RATE,
        ) {
            weightedSelectorRandom { +random(shieldedSlash, weight = 1) }
        }
        phase(DuskPhases.ABSORBING, transmog = DuskForms.ABSORBING) { weightedSelectorRandom {} }
        phase(DuskPhases.RISING, transmog = DuskForms.RISING, lockMovement = true) {
            weightedSelectorRandom {}
        }
        phase(DuskPhases.ENRAGED, transmog = DuskForms.ENRAGED, attackRate = ATTACK_RATE) {
            forceWhen(standingUnderneath, trample)
            forceWhen(varnIs(PRISON_VARN, 0), prison)
            weightedSelectorRandom {
                +random(enragedOrbs, weight = 1, requires = !WithinMeleeRange)
                +random(
                    enragedSlash,
                    weight = STYLE_KEEP,
                    requires = WithinMeleeRange and varnIs(STYLE_VARN, 0) and !TargetPraying(Melee),
                )
                +random(
                    enragedOrbs,
                    weight = STYLE_SWITCH,
                    requires = WithinMeleeRange and varnIs(STYLE_VARN, 0) and !TargetPraying(Melee),
                )
                +random(
                    enragedSlash,
                    weight = PRAYED_STYLE_KEEP,
                    requires = WithinMeleeRange and varnIs(STYLE_VARN, 0) and TargetPraying(Melee),
                )
                +random(
                    enragedOrbs,
                    weight = PRAYED_STYLE_SWITCH,
                    requires = WithinMeleeRange and varnIs(STYLE_VARN, 0) and TargetPraying(Melee),
                )
                +random(
                    enragedOrbs,
                    weight = STYLE_KEEP,
                    requires =
                        WithinMeleeRange and varnIs(STYLE_VARN, 1) and !TargetPraying(Ranged),
                )
                +random(
                    enragedSlash,
                    weight = STYLE_SWITCH,
                    requires =
                        WithinMeleeRange and varnIs(STYLE_VARN, 1) and !TargetPraying(Ranged),
                )
                +random(
                    enragedOrbs,
                    weight = PRAYED_STYLE_KEEP,
                    requires = WithinMeleeRange and varnIs(STYLE_VARN, 1) and TargetPraying(Ranged),
                )
                +random(
                    enragedSlash,
                    weight = PRAYED_STYLE_SWITCH,
                    requires = WithinMeleeRange and varnIs(STYLE_VARN, 1) and TargetPraying(Ranged),
                )
            }
        }
    }

internal val dawnSpec: BossSpec =
    boss(*DawnForms.ALL.toTypedArray()) {
        stats(attackRate = ATTACK_RATE)

        fun rangedFrom(name: String, travelTime: Int) =
            ability(
                name,
                sequence(
                    anim("seq.gg_dawn_attack_ranged"),
                    orbs(
                        travelTime = travelTime,
                        first = Roll(0..DAWN_RANGED_MAX),
                        second = Roll(0..DAWN_RANGED_MAX),
                        firstPen = PRAYED_MELEE_PENETRATION,
                        secondPen = PRAYED_MELEE_PENETRATION,
                    ),
                ),
            )
        val firstOrbs = rangedFrom("orbs", DAWN_ORB_TRAVEL)
        val laterOrbs = rangedFrom("faster_orbs", DAWN_FASTER_ORB_TRAVEL)
        val kick = ability("kick", melee("seq.gg_dawn_attack_slash", DAWN_KICK_MAX))
        val stoneBall =
            ability(
                "stone_ball",
                sequence(
                    anim("seq.gg_dawn_attack_stun"),
                    external(GuardianExternals.STONE_BALL, at = CurrentTargetTile),
                ),
            )

        // UNVERIFIED: the weights; recorded fights show 205 pairs of orbs to 13 stone balls, and
        // too few kicks to tell how often she picks one up close.
        for ((name, form) in
            listOf(
                DawnPhases.AIRBORNE to null,
                DawnPhases.LEAVING to DawnForms.LEAVING,
                DawnPhases.AIRBORNE_AGAIN to DawnForms.AIRBORNE_AGAIN,
            )) {
            phase(name, transmog = form, lockMovement = form == DawnForms.LEAVING) {
                weightedSelectorRandom {
                    if (form != DawnForms.LEAVING) {
                        +random(if (form == null) firstOrbs else laterOrbs, weight = 15)
                        +random(kick, weight = 15, requires = WithinMeleeRange)
                        +random(stoneBall, weight = 1)
                    }
                }
            }
        }
    }

private const val BLAST_MOVE_LOCK_TICKS = 7

private const val DAWN_ORB_TRAVEL = 25
private const val DAWN_FASTER_ORB_TRAVEL = 10
private const val DUSK_ORB_TRAVEL = 35

private const val STYLE_KEEP = 5
private const val STYLE_SWITCH = 1
private const val PRAYED_STYLE_KEEP = 2
private const val PRAYED_STYLE_SWITCH = 1

/** Rolls up to [max], then once more up to whatever that gave. */
private fun rerolled(max: Int): DamageExpr =
    DamageExpr.Custom { _, _ -> (0..(0..max).random()).random() }

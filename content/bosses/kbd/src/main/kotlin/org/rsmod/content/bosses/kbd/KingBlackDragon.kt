package org.rsmod.content.bosses.kbd

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.HitType
import org.rsmod.api.combat.commons.DragonfireProtection

class KingBlackDragon @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    override val spec = boss("npc.king_dragon") {

        stats(attackRate = 4)

        val melee = ability("melee") {
            anim("seq.dragon_attack")
            hit {
                damage(Accuracy(on = (0..25).roll()))
                type(Melee)
            }
        }

        val dragonFire = breath(
            name = "dragonfire",
            spotanim = "spotanim.dragon_ranged_fire_attack",
            maxHit = 65,
            type = DragonfireKing,
            unprotected = "You're horribly burnt by the dragon's fiery breath!",
        )

        val poisonBreath = breath(
            name = "poison_breath",
            spotanim = "spotanim.dragon_ranged_toxic_attack",
            unprotected = "You're badly scalded by the dragon's toxic breath!",
            special = poison(damage = 8),
        )

        val freezeBreath = breath(
            name = "freeze_breath",
            spotanim = "spotanim.dragon_ranged_ice_attack",
            unprotected = "You're chilled to the bone by the dragon's icy breath!",
            special = freeze(ticks = 10),
        )

        val shockBreath = breath(
            name = "shock_breath",
            spotanim = "spotanim.dragon_ranged_lightning_attack",
            unprotected = "You're zapped by the dragon's shocking breath!",
            special = statDrain(
                "stat.attack",
                "stat.strength",
                "stat.defence",
                "stat.ranged",
                "stat.magic",
                amount = 2,
            ),
        )

        phase("combat") {
            weightedSelectorRandom {
                +random(melee, weight = 3, requires = WithinMeleeRange)
                +random(dragonFire, weight = 3)
                +random(poisonBreath, weight = 1)
                +random(freezeBreath, weight = 1)
                +random(shockBreath, weight = 1)
            }
        }
    }

    /** A breath that hurts brings its [special] one time in two, or one in eight behind a shield or prayer. */
    private fun BossSpecBuilder.breath(
        name: String,
        spotanim: String,
        unprotected: String,
        maxHit: Int = 50,
        type: HitType = DragonfireKingSpecial,
        special: Effect = Effect.NoOp,
    ): AbilityRef = ability(name) {
        anim("seq.dragon_firebreath_all_attack")
        projectile(
            spotanim = spotanim,
            travel = "projanim.dragonfire",
            hit = Effect.Hit(
                damage = Roll(0..maxHit),
                type = type,
                onHit = sequence(
                    whenever(UNPROTECTED, Effect.Message(unprotected, CurrentTarget)),
                    whenever(
                        BLOCKING,
                        then = whenever(chance(1, 8), special),
                        otherwise = whenever(chance(1, 2), special),
                    ),
                ),
            ),
            resolveOnImpact = true,
        )
    }

    private companion object {
        val UNPROTECTED = Condition.Custom { _, target ->
            target != null && !DragonfireProtection.isProtected(target)
        }
        val BLOCKING = TargetPraying(Magic) or
            Condition.Custom { _, target -> target != null && DragonfireProtection.isShielded(target) }
    }
}

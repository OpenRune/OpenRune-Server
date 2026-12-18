package org.rsmod.content.bosses.scorpia

import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.chancesIn
import org.rsmod.api.combat.commons.types.MeleeAttackType.Stab
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid

class Scorpia @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    override val spec =
        boss("npc.scorpia") {
            stats(attackRate = ATTACK_RATE)

            val drainMeleePrayer =
                whenever(TargetPraying(Melee), statDrain("stat.prayer", amount = PRAYER_DRAIN))

            val venom = poison(POISON_DAMAGE, POISON_ODDS)

            val sting =
                ability("sting") {
                    anim("seq.scorpion_update_attack_tail")
                    soundTo("synth.scorpion_attack")
                    include(drainMeleePrayer)
                    hit {
                        damage(Accuracy(NpcMaxHit(Stab), meleeAttackType = Stab))
                        type(Melee)
                        onHit(venom, evenOnMiss = true)
                    }
                }

            val callGuardians =
                ability("call_guardians") {
                    say("Scssss!")
                    transitionTo(PHASE_GUARDED)
                    include(summonGuardians())
                }

            phase(PHASE_ALONE) { rotationSelector { +then(sting) } }
            phase(PHASE_GUARDED) { rotationSelector { +then(sting) } }

            incoming {
                // Rules see her hitpoints before the hit, so the attack that takes her below half
                // doesn't call them; the next one does, even on a splash.
                rule(InPhase(PHASE_ALONE) and HpBelow(0.5)) { run(callGuardians) }
            }
        }

    private fun summonGuardians(): Effect =
        onTiles(
            customTiles(area(offset(Self, -1, -1), offset(Self, SIZE, SIZE))) { npc, _, random ->
                tilesBeside(npc, random)
            },
            summon(
                npc = "npc.scorpia_guardian",
                radius = 0,
                centeredOn = CurrentTile,
                mode = NpcMode.None,
                duration = GUARDIAN_LIFETIME,
                owned = true,
            ),
        )

    private fun tilesBeside(npc: Npc, random: GameRandom): List<CoordGrid> {
        val free =
            (-1..SIZE)
                .flatMap { dx -> (-1..SIZE).map { dz -> npc.coords.translate(dx, dz) } }
                .filter { npc.distanceTo(it) == 1 && !deps.collision.isWalkBlocked(it) }
                .toMutableList()
        return List(minOf(GUARDIAN_COUNT, free.size)) { free.removeAt(random.of(free.size)) }
    }

    private companion object {
        private const val PHASE_ALONE = "alone"
        private const val PHASE_GUARDED = "guarded"

        private const val SIZE = 5
        private const val ATTACK_RATE = 4
        private const val PRAYER_DRAIN = 2
        private const val POISON_DAMAGE = 20
        private val POISON_ODDS = 1 chancesIn 4

        private const val GUARDIAN_COUNT = 2

        /** Finite, because an npc added for good respawns when killed. */
        private const val GUARDIAN_LIFETIME = 10_000
    }
}

package org.rsmod.content.bosses.scorpia

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.chancesIn

class ScorpiaOffspring @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    override val spec =
        boss("npc.scorpia_minion") {
            stats(attackRate = ATTACK_RATE)

            val venom = poison(POISON_DAMAGE, POISON_ODDS)

            val spit =
                ability("spit") {
                    anim("seq.small_scorpion_update_attack")
                    soundTo("synth.scorpion_attack")
                    hit {
                        damage(Accuracy(NpcMaxHit()))
                        type(Ranged)
                        onHit(venom, evenOnMiss = true)
                    }
                }

            phase("combat") { rotationSelector { +then(spit) } }
        }

    private companion object {
        private const val ATTACK_RATE = 4
        private const val POISON_DAMAGE = 6
        private val POISON_ODDS = 1 chancesIn 4
    }
}

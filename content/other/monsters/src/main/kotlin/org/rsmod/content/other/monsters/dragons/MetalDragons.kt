package org.rsmod.content.other.monsters.dragons

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.DragonfireMetal
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.not
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript

/** Bronze, iron and steel dragons: fireballs at range, mostly bites up close. */
class MetalDragons @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {
    override val spec =
        boss(
            "npc.bronze_dragon",
            "npc.bronze_dragon_strongholdcave",
            "npc.kourend_bronze_dragon",
            "npc.iron_dragon",
            "npc.iron_dragon_strongholdcave",
            "npc.kourend_iron_dragon",
            "npc.steel_dragon",
            "npc.steel_dragon_strongholdcave",
            "npc.kourend_steel_dragon",
        ) {
            stats(attackRate = 4)
            val melee = dragonMelee("seq.dragon_head_attack")
            val breath = closeBreath(DragonfireMetal)
            val fireball = fireball("synth.dragonslayer_dragonball")
            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 4, requires = WithinMeleeRange)
                    +random(breath, weight = 1, requires = WithinMeleeRange)
                    +random(fireball, weight = 1, requires = !WithinMeleeRange)
                }
            }
        }
}

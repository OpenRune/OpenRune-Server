package org.rsmod.content.other.monsters.dragons

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.Dragonfire
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript

/** Adult chromatic dragons: they only breathe on someone they could bite, one attack in six. */
class ChromaticDragons @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {
    // UNVERIFIED: a frost dragon's breath can also freeze; its odds and duration are unrecorded.
    override val spec =
        boss(
            "npc.green_dragon",
            "npc.green_dragon2",
            "npc.green_dragon3",
            "npc.green_dragon4",
            "npc.green_dragon5",
            "npc.green_dragon_myth_guild",
            "npc.green_dragon_myth_guild_2",
            "npc.wild_cave_green_dragon",
            "npc.wild_cave_green_dragon2",
            "npc.wild_cave_green_dragon3",
            "npc.blue_dragon",
            "npc.blue_dragon2",
            "npc.blue_dragon3",
            "npc.blue_dragon4",
            "npc.blue_dragon5",
            "npc.blue_dragon_strongholdcave_1",
            "npc.blue_dragon_strongholdcave_2",
            "npc.blue_dragon_strongholdcave_3",
            "npc.blue_dragon_strongholdcave_4",
            "npc.blue_dragon_strongholdcave_5",
            "npc.blue_dragon_tapoyauik_1",
            "npc.blue_dragon_tapoyauik_2",
            "npc.red_dragon",
            "npc.red_dragon2",
            "npc.red_dragon3",
            "npc.red_dragon4",
            "npc.red_dragon5",
            "npc.black_dragon",
            "npc.black_dragon2",
            "npc.black_dragon3",
            "npc.black_dragon4",
            "npc.black_dragon5",
            "npc.black_dragon_strongholdcave_1",
            "npc.black_dragon_strongholdcave_2",
            "npc.black_dragon_strongholdcave_3",
            "npc.wild_cave_black_dragon",
            "npc.wild_cave_black_dragon2",
            "npc.wild_cave_black_dragon3",
            "npc.lava_dragon",
            "npc.lava_dragon2",
            "npc.lava_dragon3",
            "npc.frost_dragon",
        ) {
            stats(attackRate = 4)
            val melee = dragonMelee("seq.dragon_attack", "seq.dragon_head_attack")
            val breath = closeBreath(Dragonfire)
            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 5, requires = WithinMeleeRange)
                    +random(breath, weight = 1, requires = WithinMeleeRange)
                }
            }
        }
}

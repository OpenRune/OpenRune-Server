package org.rsmod.content.other.monsters.dragons

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.Dragonfire
import org.rsmod.api.bosses.dsl.DragonfireMetal
import org.rsmod.api.bosses.dsl.MagicalRanged
import org.rsmod.api.bosses.dsl.Ranged
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.not
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Dragons that cast spells and breathe fire over a distance without a projectile. */
class BrutalDragons @Inject constructor(private val deps: BossDeps) : PluginScript() {
    override fun ScriptContext.startup() {
        val specs =
            listOf(
                brutalDragon("spotanim.waterblast_travel", "npc.brut_green_dragon"),
                brutalDragon(
                    "spotanim.windblast_travel",
                    "npc.kourend_blue_dragon",
                    "npc.brutal_blue_dragon_tapoyauik",
                ),
                // UNVERIFIED: no recording shows a brutal black dragon's spell.
                brutalDragon(
                    "spotanim.fireblast_travel",
                    "npc.kourend_red_dragon",
                    "npc.kourend_black_dragon",
                ),
                mithrilDragon(),
            )
        for (spec in specs) {
            BossCombat.register(this, spec, deps)
        }
    }

    /**
     * One attack in five at range is a breath. UNVERIFIED: the share of bites up close, which
     * follows the mithril dragon's.
     */
    private fun brutalDragon(spell: String, vararg npcs: String): BossSpec =
        boss(*npcs) {
            stats(attackRate = 4)
            val melee = dragonMelee("seq.dragon_attack")
            val magic = dragonSpell(spell)
            val breath = closeBreath(Dragonfire)
            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 15, requires = WithinMeleeRange)
                    +random(magic, weight = 8)
                    +random(breath, weight = 2)
                }
            }
        }

    /** 60% physical and 40% magic; one ranged or magic attack in five becomes a breath. */
    private fun mithrilDragon(): BossSpec =
        boss("npc.brut_mithril_dragon") {
            stats(attackRate = 4)
            val melee = dragonMelee("seq.dragon_attack")
            val magic = dragonSpell("spotanim.waterblast_travel")
            val breath = closeBreath(DragonfireMetal)
            val ranged =
                ability("ranged") {
                    anim("seq.brut_dragon_casting")
                    soundTo("synth.dragon_attack")
                    projectile(
                        spotanim = "spotanim.ice_arrow_travel",
                        travel = "projanim.dragon_spell",
                        hit =
                            Effect.Hit(
                                damage = Accuracy(on = npcMaxHit(), kind = MagicalRanged),
                                type = Ranged,
                            ),
                    )
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 15, requires = WithinMeleeRange)
                    +random(ranged, weight = 12, requires = !WithinMeleeRange)
                    +random(magic, weight = 8)
                    +random(breath, weight = 2, requires = WithinMeleeRange)
                    +random(breath, weight = 5, requires = !WithinMeleeRange)
                }
            }
        }
}

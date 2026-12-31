package org.rsmod.content.bosses.graardor

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.DamageExpr.Accuracy
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext

class GeneralGraardor @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    private val generalId by lazy { GENERAL.asRSCM(RSCMType.NPC) }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)

        onEvent<NpcStateEvents.Respawn> { if (npc.id == generalId) respawnDeadBodyguards(npc) }
    }

    private fun respawnDeadBodyguards(general: Npc) {
        deps.npcRepo
            .findAll(ZoneKey.from(general.coords), zoneRadius = BODYGUARD_SEARCH_RADIUS)
            .filter { it.visType.isCategoryType(BODYGUARD_CATEGORY) && it.hitpoints == 0 }
            .forEach { bodyguard ->
                bodyguard.lifecycleRespawnCycle = deps.mapClock.cycle + 1
            }
    }

    override val spec =
        boss(GENERAL) {
            stats(attackRate = 6)

            val melee =
                ability("melee") {
                    anim("seq.godwars_bandos_attack")
                    soundTo("synth.godwars_bandos_avatar_attack")
                    hit {
                        damage(Accuracy(Roll(0..60)))
                        type(Melee)
                    }
                }

            val ranged =
                ability("ranged") {
                    anim("seq.godwars_bandos_ranged")
                    spotanim("spotanim.godwars_bandos_spot", height = 30)
                    include(shockwave())
                }

            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 2, requires = WithinMeleeRange)
                    +random(ranged, weight = 1, requires = WithinMeleeRange)
                }
            }
        }

    private fun shockwave(): Effect =
        onEach(
            playersIn(ROOM),
            projectile(
                spotanim = "spotanim.godwars_bandos_proj",
                config = SHOCKWAVE,
                hit =
                    hit {
                        damage(Accuracy(Roll(15..35)))
                        type(Ranged)
                        spotanim("spotanim.windwave_impact", height = 124, onAccuracy = true)
                        missSpotanim("spotanim.failedspell_impact")
                        missSound("synth.spellfail")
                    },
            ),
        )

    private companion object {
        private const val GENERAL = "npc.godwars_bandos_avatar"
        private const val BODYGUARD_CATEGORY = "category.godwars_bandos_bodyguard"
        private const val BODYGUARD_SEARCH_RADIUS = 10

        /** The room and its door tile. */
        private val ROOM = area(spawnTile(-9, -7), spawnTile(4, 11))

        private val SHOCKWAVE =
            ProjectileConfig.fixed(
                startHeight = 0,
                endHeight = 0,
                delay = 31,
                travel = 39,
                angle = 16,
                progress = 200,
            )
    }
}

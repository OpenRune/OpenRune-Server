package org.rsmod.content.bosses.zilyana

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr.Accuracy
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext

class CommanderZilyana @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    private val avatarId by lazy { AVATAR.asRSCM(RSCMType.NPC) }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)

        onEvent<NpcStateEvents.Respawn> { if (npc.id == avatarId) respawnDeadBodyguards(npc) }

        deps.extensionRegistry.register(SPLASH) { _, npc, target, _ ->
            target.queueCombatRetaliate(npc)
        }
    }

    private fun respawnDeadBodyguards(avatar: Npc) {
        deps.npcRepo
            .findAll(ZoneKey.from(avatar.coords), zoneRadius = BODYGUARD_SEARCH_RADIUS)
            .filter { it.visType.isCategoryType(BODYGUARD_CATEGORY) && it.hitpoints == 0 }
            .forEach { bodyguard ->
                bodyguard.lifecycleRespawnCycle = deps.mapClock.cycle + 1
            }
    }

    private val magicLands: Condition =
        !TargetPraying(Magic) and
            Condition.Custom { npc, target ->
                target != null && deps.accuracy.rollMagicAccuracy(npc, target, deps.random)
            }

    override val spec =
        boss(AVATAR) {
            stats(attackRate = 2)

            val magic =
                ability("magic") {
                    anim("seq.godwars_saradomin_magic_attack")
                    sound("synth.godwars_saradomin_magic_castandfire")
                    spotanim(
                        "spotanim.godwars_saradomin_light_attk_spot",
                        delay = 30,
                        target = CurrentTarget,
                    )
                    include(lightning())
                }

            val melee =
                ability("melee") {
                    anim("seq.godwars_saradomin_attack")
                    soundTo("synth.2h_slash")
                    hit {
                        damage(Accuracy(Roll(0..27)))
                        type(Melee)
                    }
                }

            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(magic, weight = 1, requires = WithinMeleeRange)
                }
            }
        }

    private fun lightning(): Effect =
        whenever(
            magicLands,
            hit(Roll(10..20), Magic, delay = 2),
            parallel(
                mapSpotanim(
                    "spotanim.failedspell_impact",
                    CurrentTargetTile,
                    height = 124,
                    delay = 56,
                ),
                sound("synth.spellfail", delay = 56, radius = 2, at = CurrentTargetTile),
                external(SPLASH),
            ),
        )

    private companion object {
        private const val AVATAR = "npc.godwars_saradomin_avatar"
        private const val BODYGUARD_CATEGORY = "category.godwars_saradomin_bodyguard"
        private const val BODYGUARD_SEARCH_RADIUS = 10
        private const val SPLASH = "zilyana.splash"
    }
}

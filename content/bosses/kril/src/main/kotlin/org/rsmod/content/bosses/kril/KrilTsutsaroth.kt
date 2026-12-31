package org.rsmod.content.bosses.kril

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr.Accuracy
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.inv.isType
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext

class KrilTsutsaroth @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    private val avatarId by lazy { AVATAR.asRSCM(RSCMType.NPC) }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)

        onEvent<NpcStateEvents.Respawn> { if (npc.id == avatarId) respawnDeadBodyguards(npc) }

        deps.extensionRegistry.register(SMASH_DRAIN) { _, _, target, _ ->
            val spectral = target.worn[Wearpos.LeftHand.slot].isType("obj.spectral")
            val drain = target.prayerLvl / if (spectral) 4 else 2
            target.statSub("stat.prayer", constant = drain, percent = 0)
        }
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
            stats(attackRate = 6)

            val melee =
                ability("melee") {
                    anim("seq.godwars_zamorak_attack")
                    soundTo("synth.godwars_zamorak_avatar_attack")
                    hit {
                        damage(Accuracy(Roll(0..46)))
                        type(Melee)
                        onHit(BLADE_POISON)
                    }
                }

            val magic =
                ability("magic") {
                    anim("seq.godwars_zamorak_magic_attack")
                    spotanim("spotanim.godwars_zamorak_magic_attack_spot", height = 30)
                    sound("synth.godwars_zamorak_fire", delay = 30)
                    projectile(
                        spotanim = "spotanim.godwars_zamorak_magic_attack_proj",
                        config = SHOCKWAVE,
                    )
                    include(shockwave())
                }

            val prayerSmash =
                ability("prayer_smash") {
                    anim("seq.godwars_zamorak_attack")
                    say("YARRRRRRR!")
                    hit {
                        damage(35..49).roll()
                        type(Melee)
                        penetration(100)
                    }
                    include(external(SMASH_DRAIN))
                }

            phase("combat") {
                weightedSelectorRandom {
                    +random(melee, weight = 16, requires = WithinMeleeRange)
                    +random(magic, weight = 9)
                    +random(
                        prayerSmash,
                        weight = 2,
                        requires = WithinMeleeRange and TargetPraying(Melee),
                    )
                    +random(
                        melee,
                        weight = 2,
                        requires = WithinMeleeRange and !TargetPraying(Melee),
                    )
                }
            }
        }

    private fun shockwave(): Effect =
        whenever(
            magicLands,
            hit(Roll(10..30), Magic, delay = 2),
            parallel(
                spotanim(
                    "spotanim.failedspell_impact",
                    height = 124,
                    delay = 56,
                    target = CurrentTarget,
                ),
                sound("synth.spellfail", delay = 56, at = CurrentTargetTile),
                external(SPLASH),
            ),
        )

    private companion object {
        private const val AVATAR = "npc.godwars_zamorak_avatar"
        private const val BODYGUARD_CATEGORY = "category.godwars_zamorak_bodyguard"
        private const val BODYGUARD_SEARCH_RADIUS = 10
        private const val SMASH_DRAIN = "kril.prayer_smash_drain"
        private const val SPLASH = "kril.splash"

        // UNVERIFIED: 1/4 is the usual chance for melee poison; his own is not known.
        private val BLADE_POISON = poison(damage = 16, chance = 1, outOf = 4)

        private val SHOCKWAVE =
            ProjectileConfig.fixed(
                startHeight = 0,
                endHeight = 0,
                delay = 50,
                travel = 6,
                angle = 16,
                progress = 155,
            )
    }
}

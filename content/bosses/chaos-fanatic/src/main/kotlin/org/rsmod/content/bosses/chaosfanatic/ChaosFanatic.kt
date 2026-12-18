package org.rsmod.content.bosses.chaosfanatic

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ImpactRounding
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.bosses.spec.TargetExpr
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.player.worn.WornUnequipResult
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.ScriptContext

class ChaosFanatic
@Inject
constructor(deps: BossDeps, private val wornUnequipOp: WornUnequipOp) : BossPluginScript(deps) {

    override val spec =
        boss(BOSS_NPC) {
            stats(attackRate = ATTACK_RATE)

            val quote = oneOf(QUOTES.map { say(it) })

            val magic =
                ability("magic") {
                    anim(ATTACK_ANIM)
                    include(quote)
                    projectile {
                        spotanim = MAGIC_PROJECTILE
                        config = MAGIC_PROJECTILE_CONFIG
                        hit {
                            damage(Accuracy(Roll(0..MAGIC_MAX_HIT)))
                            type(Magic)
                            spotanim(MAGIC_IMPACT, height = MAGIC_IMPACT_HEIGHT)
                            missSpotanim(MAGIC_IMPACT)
                        }
                    }
                }

            val explosion =
                ability("explosion") {
                    anim(ATTACK_ANIM)
                    include(quote)
                    include(blast(CurrentTargetTile))
                    include(oneOf(outerBlastPairs()))
                    transitionTo(PHASE_RECHARGE)
                }

            val disarm =
                ability("disarm") {
                    anim(ATTACK_ANIM)
                    include(quote)
                    projectile {
                        spotanim = SPECIAL_PROJECTILE
                        config = SPECIAL_PROJECTILE_CONFIG
                        impactRounding = ImpactRounding.Up
                        onImpact = external(DISARM_IMPACT)
                    }
                }

            val finalRecharge =
                ability("final_recharge") {
                    run(magic)
                    transitionTo(PHASE_FIGHT)
                }

            phase(PHASE_FIGHT) {
                weightedSelectorRandom {
                    +random(magic, weight = MAGIC_WEIGHT)
                    +random(explosion, weight = EXPLOSION_WEIGHT)
                    +random(disarm, weight = DISARM_WEIGHT)
                }
            }

            phase(PHASE_RECHARGE) {
                weightedSelectorRandom { +random(magic, weight = 1) }
                forceEveryAttacks(RECHARGE_ATTACKS - 1, RECHARGE_ATTACKS - 1, finalRecharge)
            }
        }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        deps.extensionRegistry.register(DISARM_IMPACT) { context -> disarm(context.target) }
    }

    private fun outerBlastPairs(): List<Effect> {
        val blasts =
            SURROUNDING_OFFSETS.map { (dx, dz) -> blast(offset(CurrentTargetTile, dx, dz)) }
        return blasts.flatMapIndexed { index, first ->
            blasts.drop(index + 1).map { second -> parallel(first, second) }
        }
    }

    private fun blast(tile: TargetExpr.Single): Effect =
        projectile(
            spotanim = SPECIAL_PROJECTILE,
            config = SPECIAL_PROJECTILE_CONFIG,
            target = tile,
            impactRounding = ImpactRounding.Up,
            onImpact =
                parallel(
                    mapSpotanim(EXPLOSION_IMPACT, ImpactTile, height = EXPLOSION_IMPACT_HEIGHT),
                    whenever(
                        targetWithin(0, of = ImpactTile),
                        hit(Roll(0..EXPLOSION_MAX_HIT), Typeless),
                    ),
                ),
        )

    private fun disarm(player: Player) {
        if (!player.isValidTarget()) return
        val slot = disarmSlot(player.worn, player.inv, deps.random) ?: return
        val result = wornUnequipOp.unequip(player, slot, player.worn, player.inv)
        if (result is WornUnequipResult.Fail) return
        if (slot == Wearpos.RightHand.slot) player.clearInteraction()
        player.mes(DISARM_MESSAGE)
    }

    private companion object {
        private const val BOSS_NPC = "npc.chaos_fanatic"
        private const val PHASE_FIGHT = "fight"
        private const val PHASE_RECHARGE = "recharge"

        private const val ATTACK_RATE = 2
        private const val RECHARGE_ATTACKS = 12

        private const val MAGIC_WEIGHT = 10
        private const val EXPLOSION_WEIGHT = 4
        private const val DISARM_WEIGHT = 1

        private const val MAGIC_MAX_HIT = 21
        private const val EXPLOSION_MAX_HIT = 31
        private val SURROUNDING_OFFSETS =
            listOf(-1 to -1, -1 to 0, -1 to 1, 0 to -1, 0 to 1, 1 to -1, 1 to 0, 1 to 1)

        private const val ATTACK_ANIM = "seq.human_caststrike"

        private const val MAGIC_PROJECTILE = "spotanim.chaoselemental_spotanim_confusion_travel"
        private const val MAGIC_IMPACT = "spotanim.castlewars_catapult_splash"
        private const val MAGIC_IMPACT_HEIGHT = 100

        private const val SPECIAL_PROJECTILE = "spotanim.chaoselemental_spotanim_madness_travel"
        private const val EXPLOSION_IMPACT = "spotanim.firewave_impact"
        private const val EXPLOSION_IMPACT_HEIGHT = 50

        private const val DISARM_IMPACT = "chaosfanatic.disarm_impact"
        private const val DISARM_MESSAGE = "You have been disarmed!"

        private val QUOTES =
            listOf(
                "BURN!",
                "WEUGH!",
                "Devilish Oxen Roll!!",
                "All your wilderness are belong to them!",
                "AhehHeheuhHhahueHuUEehEahAH!",
                "I shall call him squidgy and he shall be my squidgy!!",
            )

        private val MAGIC_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 124,
                endHeight = 172,
                startDelay = 62,
                travelTime = 5,
                angle = 16,
                progress = 64,
                stepMultiplier = 10,
            )

        private val SPECIAL_PROJECTILE_CONFIG =
            ProjectileConfig.fixed(
                startHeight = 124,
                endHeight = 172,
                delay = 40,
                travel = 40,
                angle = 16,
                progress = 64,
            )
    }
}

internal fun disarmSlot(worn: Inventory, inv: Inventory, random: GameRandom): Int? {
    if (inv.freeSpace() == 0) return null
    val equipped = Wearpos.entries.filter { !it.isClientOnly && worn[it.slot] != null }
    if (equipped.isEmpty()) return null
    if (Wearpos.RightHand in equipped) return Wearpos.RightHand.slot
    return equipped[random.of(equipped.size)].slot
}

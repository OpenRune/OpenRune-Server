package org.rsmod.content.bosses.chaosfanatic

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Effect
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
                            spotanim(MAGIC_IMPACT)
                            missSpotanim(MAGIC_IMPACT)
                        }
                    }
                }

            val explosion =
                ability("explosion") {
                    anim(ATTACK_ANIM)
                    include(quote)
                    include(
                        blast(CurrentTargetTile, CENTRE_IMPACT, Roll(0..EXPLOSION_MAX_HIT))
                    )
                    include(
                        oneOf(
                            outerBlasts(1 to 0, 0 to 1),
                            outerBlasts(0 to 1, -1 to 0),
                            outerBlasts(-1 to 0, 0 to -1),
                            outerBlasts(0 to -1, 1 to 0),
                        )
                    )
                    transitionTo(PHASE_RECHARGE)
                }

            val disarm =
                ability("disarm") {
                    anim(ATTACK_ANIM)
                    include(quote)
                    projectile {
                        spotanim = SPECIAL_PROJECTILE
                        config = SPECIAL_PROJECTILE_CONFIG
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

    private fun outerBlasts(vararg offsets: Pair<Int, Int>): Effect =
        parallel(
            *offsets
                .map { (dx, dz) ->
                    blast(offset(CurrentTargetTile, dx, dz), OUTER_IMPACT, Roll(OUTER_DAMAGE))
                }
                .toTypedArray()
        )

    private fun blast(tile: TargetExpr.Single, impact: String, damage: Roll): Effect =
        projectile(
            spotanim = SPECIAL_PROJECTILE,
            config = SPECIAL_PROJECTILE_CONFIG,
            target = tile,
            onImpact =
                parallel(
                    mapSpotanim(impact, ImpactTile),
                    whenever(targetWithin(0, of = ImpactTile), hit(damage, Typeless)),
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
        private val OUTER_DAMAGE = 12..22

        private const val ATTACK_ANIM = "seq.human_caststrike"

        private const val MAGIC_PROJECTILE = "spotanim.chaoselemental_spotanim_confusion_travel"
        private const val MAGIC_IMPACT = "spotanim.castlewars_catapult_splash"

        private const val SPECIAL_PROJECTILE = "spotanim.chaoselemental_spotanim_madness_travel"
        private const val CENTRE_IMPACT = "spotanim.chaoselemental_spotanim_madness_impact"
        private const val OUTER_IMPACT = "spotanim.firewave_impact"

        private const val DISARM_IMPACT = "chaosfanatic.disarm_impact"
        private const val DISARM_MESSAGE = "The Chaos Fanatic disarms you!"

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
                startHeight = 168,
                endHeight = 120,
                startDelay = 55,
                travelTime = 29,
                angle = 15,
                progress = 32,
                stepMultiplier = 5,
            )

        private val SPECIAL_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 168,
                endHeight = 120,
                startDelay = 55,
                travelTime = 60,
                angle = 55,
                progress = 32,
                stepMultiplier = 5,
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

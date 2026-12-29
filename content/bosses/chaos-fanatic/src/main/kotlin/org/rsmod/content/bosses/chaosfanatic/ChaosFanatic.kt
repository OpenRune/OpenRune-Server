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
            val magicCastSound = Effect.Sound(CAST_SOUND, radius = MAGIC_CAST_SOUND_RADIUS)

            val magic =
                ability("magic") {
                    anim(ATTACK_ANIM)
                    include(quote)
                    projectile {
                        spotanim = MAGIC_PROJECTILE
                        config = MAGIC_PROJECTILE_CONFIG
                        launchSound = magicCastSound
                        hit {
                            damage(Accuracy(Roll(0..MAGIC_MAX_HIT)))
                            type(Magic)
                            spotanim(MAGIC_IMPACT, onAccuracy = true)
                            spotanimSound(IMPACT_SOUND)
                        }
                    }
                }

            val explosion =
                ability("explosion") {
                    anim(ATTACK_ANIM)
                    sound(
                        CAST_SOUND,
                        radius = EXPLOSION_CAST_SOUND_RADIUS,
                        loops = EXPLOSION_CAST_SOUND_LOOPS,
                    )
                    include(blast(CurrentTargetTile, stagger = 0, CENTRE_IMPACT))
                    include(outerBlast(SECOND_BLAST_STAGGER))
                    include(outerBlast(THIRD_BLAST_STAGGER))
                    transitionTo(PHASE_RECHARGE)
                }

            val disarm =
                ability("disarm") {
                    anim(ATTACK_ANIM)
                    include(quote)
                    projectile {
                        spotanim = SPECIAL_PROJECTILE
                        config = DISARM_PROJECTILE_CONFIG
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
        deps.extensionRegistry.register(DISARM_IMPACT) { context ->
            wornUnequipOp.disarm(context.target, deps.random)
        }
    }

    private fun outerBlast(stagger: Int): Effect =
        oneOf(
            OUTER_OFFSETS.map { (dx, dz) ->
                blast(offset(CurrentTargetTile, dx, dz), stagger, OUTER_IMPACT)
            }
        )

    private fun blast(tile: TargetExpr.Single, stagger: Int, impact: String): Effect =
        withTile(
            BLAST_TILE,
            tile,
            parallel(
                projectile(
                    spotanim = SPECIAL_PROJECTILE,
                    config = blastProjectile(stagger),
                    target = tile(BLAST_TILE),
                ),
                // Not onImpact, which runs a tick after the projectile lands.
                after(BLAST_LAND_TICKS, blastImpact(stagger, impact), requireAlive = false),
            ),
        )

    private fun blastImpact(stagger: Int, impact: String): Effect =
        parallel(
            mapSpotanim(
                impact,
                tile(BLAST_TILE),
                height = EXPLOSION_IMPACT_HEIGHT,
                delay = stagger,
            ),
            sound(
                IMPACT_SOUND,
                radius = EXPLOSION_IMPACT_SOUND_RADIUS,
                at = tile(BLAST_TILE),
                delay = stagger,
            ),
            whenever(
                targetWithin(0, of = tile(BLAST_TILE)),
                hit(Roll(0..EXPLOSION_MAX_HIT), Typeless),
            ),
        )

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
        private const val OUTER_BLAST_RADIUS = 3
        private val OUTER_OFFSETS =
            (-OUTER_BLAST_RADIUS..OUTER_BLAST_RADIUS).flatMap { dx ->
                (-OUTER_BLAST_RADIUS..OUTER_BLAST_RADIUS).map { dz -> dx to dz }
            }

        private const val ATTACK_ANIM = "seq.human_casting"
        private const val CAST_SOUND = "synth.thrown"
        private const val MAGIC_CAST_SOUND_RADIUS = 8
        private const val EXPLOSION_CAST_SOUND_RADIUS = 10
        private const val EXPLOSION_CAST_SOUND_LOOPS = 3
        private const val IMPACT_SOUND = "synth.chinchompa_explode"

        private const val MAGIC_PROJECTILE = "spotanim.chaoselemental_spotanim_confusion_travel"
        private const val MAGIC_IMPACT = "spotanim.castlewars_catapult_splash"

        private const val SPECIAL_PROJECTILE = "spotanim.chaoselemental_spotanim_madness_travel"
        private const val CENTRE_IMPACT = "spotanim.chaoselemental_spotanim_madness_impact"
        private const val OUTER_IMPACT = "spotanim.firewave_impact"
        private const val EXPLOSION_IMPACT_HEIGHT = 75
        private const val EXPLOSION_IMPACT_SOUND_RADIUS = 5
        private const val BLAST_TILE = "blast"
        private const val BLAST_LAND_TICKS = 5
        private const val SECOND_BLAST_STAGGER = 2
        private const val THIRD_BLAST_STAGGER = 4

        private const val DISARM_IMPACT = "chaosfanatic.disarm_impact"

        private val QUOTES =
            listOf(
                "BURN!",
                "WEUGH!",
                "Devilish Oxen Roll!",
                "All your wilderness are belong to them!",
                "AhehHeheuhHhahueHuUEehEahAh",
                "I shall call him squidgy and he shall be my squidgy!",
            )

        private val MAGIC_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 163,
                endHeight = 146,
                startDelay = 41,
                travelTime = 5,
                angle = 15,
                progress = 11,
                stepMultiplier = 5,
            )

        // UNVERIFIED: every value of the disarm projectile.
        private val DISARM_PROJECTILE_CONFIG =
            ProjectileConfig.fixed(
                startHeight = 124,
                endHeight = 172,
                delay = 40,
                travel = 40,
                angle = 16,
                progress = 64,
            )

        private fun blastProjectile(stagger: Int) =
            ProjectileConfig.fixed(
                startHeight = 163,
                endHeight = 10,
                delay = 41 + stagger,
                travel = 109,
                angle = 40,
                progress = 11,
            )
    }
}

private const val DISARM_MESSAGE = "You have been disarmed!"

internal fun WornUnequipOp.disarm(player: Player, random: GameRandom) {
    if (!player.isValidTarget()) return
    val slot = disarmSlot(player.worn, player.inv, random) ?: return
    val result = unequip(player, slot, player.worn, player.inv)
    if (result is WornUnequipResult.Fail) return
    if (slot == Wearpos.RightHand.slot) player.clearInteraction()
    player.mes(DISARM_MESSAGE)
}

internal fun disarmSlot(worn: Inventory, inv: Inventory, random: GameRandom): Int? {
    if (inv.freeSpace() == 0) return null
    val equipped = Wearpos.entries.filter { !it.isClientOnly && worn[it.slot] != null }
    if (equipped.isEmpty()) return null
    if (Wearpos.RightHand in equipped) return Wearpos.RightHand.slot
    return equipped[random.of(equipped.size)].slot
}

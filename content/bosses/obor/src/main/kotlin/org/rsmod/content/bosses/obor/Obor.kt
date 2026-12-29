package org.rsmod.content.bosses.obor

import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class Obor @Inject constructor(deps: BossDeps) : BossPluginScript(deps) {

    override val spec =
        boss(OBOR) {
            stats(attackRate = ATTACK_RATE)

            val stamp =
                ability("stamp") {
                    anim("seq.giant_basic_stamp")
                    include(rockfall())
                    hit {
                        damage(Accuracy(Roll(0..RANGED_MAX_HIT)))
                        type(Ranged)
                        delay = STAMP_HIT_DELAY
                        penetration(MISSILES_PENETRATION)
                        noReaction(retaliate = true)
                    }
                    include(whenever(!BesideTarget, chaseAfterStamp()))
                }

            val swing =
                ability("swing") {
                    anim("seq.giant_update_fire_attack", delay = SWING_CYCLES)
                    include(
                        whenever(
                            chance(1, SHOVE_CHANCE),
                            whenever(chance(1, KNOCKDOWN_CHANCE), knockdown(), knockback()),
                            swingHit(),
                        )
                    )
                }

            phase("combat") {
                weightedSelectorRandom {
                    +random(stamp, weight = 1)
                    +random(swing, weight = 1, requires = BesideTarget)
                    +random(swing, weight = 1, requires = BesideTarget and TargetPraying(Ranged))
                }
            }
        }

    override fun ScriptContext.startup() {
        deps.extensionRegistry.register(INTERRUPT_TARGET) { _, _, target, _ ->
            target.clearInteraction()
        }
        BossCombat.register(this, spec, deps)
    }

    private fun rockfall(): Effect =
        withTile(
            RUBBLE,
            offset(Self, 0, 1),
            parallel(
                mapSpotanim("spotanim.earthblast_impact", tile(RUBBLE), delay = RUBBLE_CYCLES),
                after(1, parallel(rockLine(), soundTo("synth.stone_impact"), rumble())),
                stopShake(),
            ),
        )

    /** The last rock drops on wherever the target stands a tick after the stamp. */
    private fun rockLine(): Effect =
        parallel(
            *Array(MAX_ROCKS) { index ->
                val step = index + 1
                val cycles = step * ROCK_STEP_CYCLES
                whenever(
                    !targetWithin(step - 1, of = tile(RUBBLE)),
                    parallel(
                        mapSpotanim(
                            "spotanim.rockfall",
                            lineStep(tile(RUBBLE), CurrentTargetTile, step),
                            height = ROCK_HEIGHT,
                            delay = cycles,
                        ),
                        whenever(
                            targetWithin(step, of = tile(RUBBLE)),
                            playerAnim("seq.human_rockfall_merge", delay = cycles),
                        ),
                    ),
                )
            }
        )

    private fun chaseAfterStamp(): Effect =
        whenever(
            TargetPraying(Ranged),
            approach(CHASE_TICKS),
            whenever(chance(1, CHASE_CHANCE), approach(CHASE_TICKS)),
        )

    private fun swingHit(): Effect = hit(swingDamage(), Melee, delay = SWING_HIT_DELAY)

    private fun knockback(): Effect =
        parallel(
            pushBack(
                "seq.human_troll_flyback",
                tiles = KNOCKBACK_TILES,
                stunTicks = KNOCKBACK_TICKS,
                startCycle = SWING_CYCLES,
                endCycle = KNOCKBACK_END_CYCLES,
            ),
            shoveHit(delay = KNOCKBACK_TICKS),
        )

    private fun knockdown(): Effect =
        parallel(
            after(
                1,
                parallel(
                    external(INTERRUPT_TARGET),
                    playerAnim("seq.human_knockdown", delay = SWING_CYCLES),
                    spotanim(
                        "spotanim.earthstrike_impact",
                        height = KNOCKDOWN_IMPACT_HEIGHT,
                        delay = SWING_CYCLES,
                        target = CurrentTarget,
                    ),
                    soundTo("synth.earth_giant_attack"),
                    shake(),
                ),
            ),
            stopShake(),
            shoveHit(delay = SWING_HIT_DELAY, retaliate = false),
        )

    private fun shoveHit(delay: Int, retaliate: Boolean = true): Effect =
        hit {
            damage(swingDamage())
            type(Melee)
            this.delay = delay
            noReaction(retaliate = retaliate)
        }

    private fun swingDamage() =
        Accuracy(Roll(0..MELEE_MAX_HIT), meleeAttackType = MeleeAttackType.Crush)

    private fun rumble(): Effect = parallel(soundTo("synth.contact_rumble"), shake())

    private fun shake(): Effect =
        camShake(CamShakeAxis.PAN_UP_DOWN, SHAKE_RANDOM..SHAKE_RANDOM, CurrentTarget, rate = 1)

    private fun stopShake(): Effect =
        after(2, camShake(CamShakeAxis.PAN_UP_DOWN, 0..0, CurrentTarget), requireAlive = false)

    internal companion object {
        const val OBOR = "npc.hillgiant_boss"
        private const val INTERRUPT_TARGET = "obor.interrupt_target"

        private const val ATTACK_RATE = 6
        private const val RANGED_MAX_HIT = 26
        private const val MELEE_MAX_HIT = 22
        private const val MISSILES_PENETRATION = 50
        private const val STAMP_HIT_DELAY = 3
        private const val SWING_HIT_DELAY = 2

        private const val CHASE_CHANCE = 3
        private const val CHASE_TICKS = 3

        private const val RUBBLE = "rubble"
        private const val RUBBLE_CYCLES = 40
        private const val MAX_ROCKS = 20
        private const val ROCK_STEP_CYCLES = 6
        private const val ROCK_HEIGHT = 96
        private const val SHAKE_RANDOM = 4

        private const val SHOVE_CHANCE = 4
        private const val KNOCKDOWN_CHANCE = 3
        private const val SWING_CYCLES = 20
        // UNVERIFIED: the distance.
        private const val KNOCKBACK_TILES = 5
        private const val KNOCKBACK_TICKS = 2
        // UNVERIFIED: when the slide ends.
        private const val KNOCKBACK_END_CYCLES = 40
        private const val KNOCKDOWN_IMPACT_HEIGHT = 160

        private val BesideTarget =
            Condition.Custom { npc, target -> target != null && npc.isBeside(target.coords) }

        /** Next to one of the four sides; a target on a corner is out of his reach. */
        private fun Npc.isBeside(tile: CoordGrid): Boolean {
            val dx = tile.x - tile.x.coerceIn(coords.x, coords.x + size - 1)
            val dz = tile.z - tile.z.coerceIn(coords.z, coords.z + size - 1)
            return tile.level == coords.level && dx * dx + dz * dz == 1
        }
    }
}

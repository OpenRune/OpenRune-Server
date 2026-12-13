package org.rsmod.content.bosses.yama

import dev.openrune.types.NpcMode
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.content.bosses.yama.YamaElements.FIRE
import org.rsmod.content.bosses.yama.YamaElements.SHADOW
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** Phase 2's specials: Meteor Strike replaces the fire special, Shadow Stomp the shadow one. */
internal object YamaPhaseTwo {
    private val STOMP_PROJECTILE =
        ProjectileConfig.fixed(startHeight = 10, endHeight = 10, delay = 0, travel = 90, angle = 127, progress = 150)

    val meteor: Effect =
        sequence(
            say("Colabi, infernus"),
            anim("seq.npc_yama01_stomp01"),
            spotanim("spotanim.vfx_yama_meteor_spotanim01"),
            after(
                METEOR_SPAWN,
                summon(
                    "npc.yama_meteor_npc",
                    radius = 0,
                    centeredOn = offset(CurrentTargetTile, -METEOR_HALF, -METEOR_HALF),
                    mode = NpcMode.None,
                    duration = METEOR_LIFETIME,
                    owned = true,
                    behaviour = meteorLife(),
                ),
            ),
        )

    val stomp: Effect =
        sequence(
            say("Ven, umbra eclipta"),
            anim("seq.npc_yama01_stomp01"),
            spotanim("spotanim.vfx_yama_shadow_root_spotanim_01"),
            after(
                STOMP_PROJECTILE_AT,
                projectile(
                    "spotanim.vfx_yama_shadow_root_projectile_01",
                    config = STOMP_PROJECTILE,
                    impactLead = 1,
                    onImpact =
                        whenever(
                            SHADOW.immune,
                            SHADOW.absorbed,
                            sequence(
                                spotanimOn(CurrentTarget, "spotanim.vfx_yama_shadow_root_impact_01"),
                                hit {
                                    // UNVERIFIED: only the maximum is known.
                                    damage(Roll(0..STOMP_MAX))
                                    type(Typeless)
                                    delay = 1
                                    hazard()
                                },
                                freeze(STOMP_ROOT),
                                statDrain("stat.prayer", amount = STOMP_DRAIN),
                            ),
                        ),
                ),
            ),
        )

    private fun meteorLife(): Effect =
        sequence(
            anim("seq.vfx_yama_meteor_impact_02"),
            spotanim("spotanim.vfx_yama_meteor_projectile_02"),
            after(
                BLAST_AT,
                sequence(
                    onEach(
                        playersIn(YamaHazards.ARENA),
                        whenever(
                            Condition.Custom { meteor, player -> player != null && distance(meteor, player) <= BLAST_REACH },
                            whenever(
                                FIRE.immune,
                                FIRE.absorbed,
                                hit {
                                    damage(DamageExpr.Custom { meteor, player -> blastDamage(distance(meteor, player)) })
                                    type(Typeless)
                                    delay = 1
                                    hazard()
                                },
                            ),
                        ),
                    ),
                    onEach(
                        playersIn(YamaHazards.ARENA),
                        sequence(
                            camShake(CamShakeAxis.LEFT_RIGHT, SHAKE_MIN..SHAKE_MAX, CurrentTarget),
                            camShake(CamShakeAxis.UP_DOWN, SHAKE_MIN..SHAKE_MAX, CurrentTarget),
                            camShake(CamShakeAxis.FORWARDS_BACKWARDS, SHAKE_MIN..SHAKE_MAX, CurrentTarget),
                            after(SHAKE_RESET, camReset(), requireAlive = false),
                        ),
                    ),
                ),
            ),
            after(DESPAWN_AT, despawnSelf()),
        )

    /** Lethal at the centre and one tile out, then 80 and 40. */
    private fun blastDamage(distance: Int): Int =
        when (distance) {
            0,
            1 -> LETHAL
            2 -> 80
            else -> 40
        }

    private fun distance(meteor: Npc, player: Player): Int =
        meteor.coords.translate(METEOR_HALF, METEOR_HALF).chebyshevDistance(player.coords)

    private const val METEOR_HALF = 3
    private const val METEOR_SPAWN = 2
    private const val BLAST_AT = 4
    private const val DESPAWN_AT = 8
    private const val METEOR_LIFETIME = 14
    private const val BLAST_REACH = 3
    private const val SHAKE_MIN = 5
    private const val SHAKE_MAX = 8
    private const val SHAKE_RESET = 1
    private const val LETHAL = 999

    private const val STOMP_PROJECTILE_AT = 2
    private const val STOMP_MAX = 80
    private const val STOMP_ROOT = 2
    private const val STOMP_DRAIN = 10
}

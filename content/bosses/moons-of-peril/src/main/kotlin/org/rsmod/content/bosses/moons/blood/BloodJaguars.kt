package org.rsmod.content.bosses.moons.blood

import dev.openrune.types.NpcMode
import org.rsmod.api.bosses.dsl.Centre
import org.rsmod.api.bosses.dsl.after
import org.rsmod.api.bosses.dsl.anim
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.invulnerable
import org.rsmod.api.bosses.dsl.message
import org.rsmod.api.bosses.dsl.oneOf
import org.rsmod.api.bosses.dsl.parallel
import org.rsmod.api.bosses.dsl.projectile
import org.rsmod.api.bosses.dsl.repeat
import org.rsmod.api.bosses.dsl.sequence
import org.rsmod.api.bosses.dsl.setPlayerVar
import org.rsmod.api.bosses.dsl.spawnTile
import org.rsmod.api.bosses.dsl.summon
import org.rsmod.api.bosses.dsl.vulnerable
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.content.bosses.moons.Moon
import org.rsmod.content.bosses.moons.MoonsExternals
import org.rsmod.content.bosses.moons.MoonsFights
import org.rsmod.content.bosses.moons.threatCircle

internal object BloodJaguars {
    private const val AD_HP_START = 25
    private const val JAGUAR_NPC = "npc.pmoon_boss_jaguar"
    private const val JAGUAR_TICKS = 48
    private const val OVERLAY_TICKS = 42
    private const val SPAWN_TICK = 2
    private const val SAP_TICK = 3
    private const val POOL_FIRST_TICK = 7
    private const val BURN_FIRST_TICK = 8
    private const val ATTACK_FIRST_TICK = 10
    private const val LEAVE_TICK = 45
    private const val VULNERABLE_TICK = 47
    private const val PERIOD = 6
    private const val POOL_WAVES = 7
    private const val ATTACK_COUNT = 6
    private const val CAST_DELAY = 30
    private const val POOL_DRAIN_SOUND_AFTER = 4
    private const val RAISE_SPOTANIM = "spotanim.fx_wardens_charging01"
    private const val RAISE_SYNTH = "synth.varl_pm_blood_jaguar_spawn_04"
    private const val LEAVE_SYNTH = "synth.varl_pm_blood_jaguar_despawn_02"
    private const val POOL_FALL_SYNTH = "synth.varl_pm_blood_pool_fall_05"
    private const val POOL_SYNTH = "synth.varl_pm_blood_pool_single_spawn_06"
    private const val POOL_DRAIN_SYNTH = "synth.varl_pm_blood_pool_single_despawn_08"
    private const val DRAINED_MESSAGE =
        "<col=ff3045>You suddenly feel drained. A blood jaguar is shaping from your blood!</col>"
    private val RAISE = ProjectileConfig.fixed(350, 0, 0, 50, 32)

    private val OVERLAY_NPCS =
        listOf(
            "npc.pmoon_boss_overlay_new",
            "npc.pmoon_boss_overlay_quarter_waxing",
            "npc.pmoon_boss_overlay_half_waxing",
            "npc.pmoon_boss_overlay_threequarters_waxing",
            "npc.pmoon_boss_overlay_full",
            "npc.pmoon_boss_overlay_threequarter_waning",
            "npc.pmoon_boss_overlay_half_waning",
            "npc.pmoon_boss_overlay_quarter_waning",
        )

    private val RING = Moon.JAGUAR_OFFSETS.map { (dx, dz) -> spawnTile(dx, dz) }

    private fun safeGlyph(glyph: Int): Effect {
        val (dx, dz) = Moon.GLYPH_OFFSETS[glyph]
        return sequence(
            BloodArena.toFighters(
                parallel(
                    setPlayerVar(MoonsFights.CURRENT_FOCUS, glyph),
                    setPlayerVar(MoonsFights.AD_HP, AD_HP_START),
                )
            ),
            after(
                SPAWN_TICK,
                summon(
                    OVERLAY_NPCS[glyph],
                    radius = 0,
                    centeredOn = spawnTile(dx, dz),
                    mode = NpcMode.None,
                    duration = OVERLAY_TICKS,
                ),
            ),
        )
    }

    private fun raise(): Effect =
        parallel(
            *RING.map { tile ->
                    projectile(RAISE_SPOTANIM, config = RAISE, from = Centre, target = tile)
                }
                .toTypedArray()
        )

    private fun spawnJaguars(): Effect =
        parallel(
            *RING.map { tile ->
                    summon(
                        JAGUAR_NPC,
                        radius = 0,
                        centeredOn = tile,
                        mode = NpcMode.None,
                        duration = JAGUAR_TICKS,
                        onSummon = MoonsExternals.JAGUAR_SPAWN,
                        onSummonParams = Moon.Blood,
                    )
                }
                .toTypedArray()
        )

    private fun poolWave(first: Boolean): Effect =
        parallel(
            external(MoonsExternals.RING_POOLS, params = first),
            BloodArena.heard(POOL_FALL_SYNTH),
            BloodArena.heard(POOL_SYNTH),
            after(POOL_DRAIN_SOUND_AFTER, BloodArena.heard(POOL_DRAIN_SYNTH)),
        )

    val timeline: Effect =
        parallel(
            invulnerable(),
            external(MoonsExternals.OPS_HIDE),
            external(MoonsExternals.FOCUS, params = Moon.NEW_MOON),
            oneOf(Moon.SAFE_GLYPHS.map(::safeGlyph)),
            raise(),
            after(1, BloodArena.heard(RAISE_SYNTH)),
            after(SPAWN_TICK, parallel(spawnJaguars(), external(MoonsExternals.OVERLAYS))),
            after(
                SAP_TICK,
                parallel(BloodArena.toFighters(message(DRAINED_MESSAGE)), external(MoonsExternals.SAP)),
            ),
            after(
                SAP_TICK,
                repeat(POOL_WAVES, gap = PERIOD, effect = anim("seq.npc_djinn_01_magic", delay = CAST_DELAY)),
            ),
            after(POOL_FIRST_TICK, poolWave(first = true)),
            after(
                POOL_FIRST_TICK + PERIOD,
                repeat(POOL_WAVES - 1, gap = PERIOD, effect = poolWave(first = false)),
            ),
            after(
                BURN_FIRST_TICK,
                repeat(
                    LEAVE_TICK - BURN_FIRST_TICK,
                    gap = 1,
                    effect = BloodArena.toFighters(external(MoonsExternals.BURN)),
                ),
            ),
            after(
                ATTACK_FIRST_TICK,
                repeat(ATTACK_COUNT, gap = PERIOD, effect = external(MoonsExternals.JAGUAR_ATTACK)),
            ),
            after(
                LEAVE_TICK,
                parallel(
                    BloodArena.toFighters(setPlayerVar(MoonsFights.CURRENT_FOCUS, Moon.NEW_MOON)),
                    external(MoonsExternals.JAGUARS_LEAVE),
                    BloodArena.heard(LEAVE_SYNTH),
                ),
            ),
            after(
                VULNERABLE_TICK,
                parallel(external(MoonsExternals.OPS_SHOW), vulnerable(), threatCircle(Moon.NEW_MOON + 1)),
            ),
        )
}

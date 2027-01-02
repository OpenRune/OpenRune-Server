package org.rsmod.content.bosses.moons.blood

import org.rsmod.api.bosses.dsl.after
import org.rsmod.api.bosses.dsl.anim
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.invulnerable
import org.rsmod.api.bosses.dsl.locAnim
import org.rsmod.api.bosses.dsl.parallel
import org.rsmod.api.bosses.dsl.removeLoc
import org.rsmod.api.bosses.dsl.repeat
import org.rsmod.api.bosses.dsl.sequence
import org.rsmod.api.bosses.dsl.setPlayerVar
import org.rsmod.api.bosses.dsl.sound
import org.rsmod.api.bosses.dsl.spawnLoc
import org.rsmod.api.bosses.dsl.spawnTile
import org.rsmod.api.bosses.dsl.vulnerable
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.content.bosses.moons.Moon
import org.rsmod.content.bosses.moons.MoonsExternals
import org.rsmod.content.bosses.moons.threatCircle

internal object BloodRain {
    private const val THROW_TICK = 3
    private const val FIRE_TICK = 4
    private const val FIRST_BURST_TICK = 5
    private const val RAIN_SOUND_TICK = 6
    private const val DISAPPEAR_TICK = 8
    private const val FIRST_BASS_TICK = 9
    private const val HIDE_TICK = 10
    private const val SECOND_RAIN_SOUND_TICK = 20
    private const val CIRCLE_TICK = 25
    private const val RETURN_TICK = 26
    private const val FIRE_REMOVE_TICK = 31
    private const val BURSTS = 5
    private const val BURST_PERIOD = 4
    private const val BASS_TICKS = 20
    private const val RAIN_STRAIN = 60
    private const val SOUND_RADIUS = 20
    private const val FIRE_CASCADE_DELAY = 25
    private const val FIRE_LOOP_DELAY = 255
    private const val HIDE_NPC = "varbit.pmoon_boss_hide_npc"
    private const val FIRE_LOC = "loc.pmoon_boss_blood_fire"
    private const val FIRE_CASCADE_SYNTH = "synth.varl_pm_blood_fire_cascade_spawn_01"
    private const val FIRE_SYNTH = "synth.varl_pm_blood_fire_area_01"
    private const val POOL_SYNTH = "synth.varl_pm_blood_pool_spawn_14"
    private const val POOL_BASS_SYNTH = "synth.varl_pm_blood_pool_bass_spawn_03"
    private val RAIN_SYNTHS =
        listOf(
            "synth.varl_pm_blood_rain_02",
            "synth.varl_pm_blood_rain_layer_01",
            "synth.varl_pm_blood_rain_drip_layer_01",
        )
    private val FIRE_SEQS =
        listOf(
            "seq.fx_fire02_spawn_idle",
            "seq.fx_fire02_spawn_idle_delay_1",
            "seq.fx_fire02_spawn_idle_delay_2",
            "seq.fx_fire02_spawn_idle_delay_3",
            "seq.fx_fire02_spawn_idle_delay_4",
        )
    private val CENTRE = spawnTile(Moon.BOSS_SIZE / 2, Moon.BOSS_SIZE / 2)
    private val FIRE_EDGES = listOf(Moon.RAIN_SPAN.first - 1, Moon.RAIN_SPAN.last + 1)

    private fun lightFire(): Effect =
        parallel(
            *Moon.RAIN_SPAN.flatMap { along ->
                    val fromEnd = minOf(along - Moon.RAIN_SPAN.first, Moon.RAIN_SPAN.last - along)
                    val seq = FIRE_SEQS[fromEnd.coerceAtMost(FIRE_SEQS.lastIndex)]
                    FIRE_EDGES.flatMap { edge ->
                        val column = spawnTile(edge, along)
                        val row = spawnTile(along, edge)
                        listOf(
                            spawnLoc(FIRE_LOC, column),
                            locAnim(column, seq),
                            spawnLoc(FIRE_LOC, row, angle = 1),
                            locAnim(row, seq),
                        )
                    }
                }
                .toTypedArray()
        )

    private fun putOutFire(): Effect =
        parallel(
            *Moon.RAIN_SPAN.flatMap { along ->
                    FIRE_EDGES.flatMap { edge ->
                        listOf(removeLoc(spawnTile(edge, along)), removeLoc(spawnTile(along, edge)))
                    }
                }
                .toTypedArray()
        )

    private fun rainSound(synth: String, delay: Int = 0): Effect =
        sound(synth, radius = SOUND_RADIUS, at = CENTRE, delay = delay, size = SOUND_RADIUS)

    private fun rainSounds(): Effect = parallel(*RAIN_SYNTHS.map { rainSound(it) }.toTypedArray())

    private fun burst(): Effect =
        parallel(
            external(MoonsExternals.STRAIN, params = RAIN_STRAIN),
            BloodArena.heard(POOL_SYNTH),
            after(2, parallel(BloodArena.heard(POOL_SYNTH), external(MoonsExternals.RAIN_POOLS, params = false))),
            after(3, parallel(BloodArena.heard(POOL_SYNTH), external(MoonsExternals.RAIN_POOLS, params = false))),
            after(4, BloodArena.heard(POOL_SYNTH)),
            after(5, external(MoonsExternals.RAIN_POOLS, params = true)),
        )

    private fun hideMoon(hidden: Int): Effect = BloodArena.toFighters(setPlayerVar(HIDE_NPC, hidden))

    val timeline: Effect =
        parallel(
            invulnerable(),
            external(MoonsExternals.OPS_HIDE),
            external(MoonsExternals.FOCUS, params = Moon.FULL_MOON),
            after(
                THROW_TICK,
                parallel(
                    anim("seq.npc_djinn_01_magic"),
                    external(MoonsExternals.RAIN_THROW),
                    rainSound(FIRE_CASCADE_SYNTH, FIRE_CASCADE_DELAY),
                ),
            ),
            after(FIRE_TICK, lightFire()),
            after(FIRST_BURST_TICK, repeat(BURSTS, gap = BURST_PERIOD, effect = burst())),
            after(
                RAIN_SOUND_TICK,
                parallel(rainSound(FIRE_SYNTH), rainSound(FIRE_SYNTH, FIRE_LOOP_DELAY), rainSounds()),
            ),
            after(DISAPPEAR_TICK, anim("seq.npc_djinn_01_teleport_idle_disappear")),
            after(FIRST_BASS_TICK, repeat(BASS_TICKS, gap = 1, effect = BloodArena.heard(POOL_BASS_SYNTH))),
            after(HIDE_TICK, hideMoon(1)),
            after(SECOND_RAIN_SOUND_TICK, rainSounds()),
            after(CIRCLE_TICK, threatCircle(Moon.FULL_MOON + 1)),
            after(
                RETURN_TICK,
                sequence(
                    anim("seq.npc_djinn_01_teleport_idle_appear"),
                    hideMoon(0),
                    external(MoonsExternals.OPS_SHOW),
                    vulnerable(),
                ),
            ),
            after(FIRE_REMOVE_TICK, putOutFire()),
        )
}

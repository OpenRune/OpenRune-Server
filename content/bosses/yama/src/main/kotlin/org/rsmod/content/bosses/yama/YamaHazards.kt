package org.rsmod.content.bosses.yama

import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.content.bosses.yama.YamaElements.FIRE
import org.rsmod.content.bosses.yama.YamaElements.SHADOW
import org.rsmod.content.bosses.yama.YamaVarns.HAZARD
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** The shadow wave and the fire streaks that precede every special but a phase's first. */
internal object YamaHazards {
    private val FLOOR: Set<Pair<Int, Int>> =
        YamaArena.FLOOR_ROWS.flatMap { (dz, xs) -> xs.map { dx -> dx to dz } }.toSet()

    val ARENA = area(spawnTile(-13, -9), spawnTile(18, 18))

    const val WAVE = 0
    const val STREAKS = 1

    /** Ticks from the standard that schedules it to the hazard: both end up the same distance before the special. */
    const val WAVE_LEAD = 6
    const val STREAKS_LEAD = 7

    /** The hazard due before the next special; each one hands over to the other. */
    fun next(phaseTwo: Boolean): Effect =
        switch(
            HAZARD,
            WAVE to after(WAVE_LEAD, if (phaseTwo) bothCorners() else oneOf(shadowWave(southEast = false), shadowWave(southEast = true))),
            STREAKS to after(STREAKS_LEAD, fireStreaks(phaseTwo)),
        )

    /**
     * A wall of shadow sweeps the floor from one south corner. The front reaches each tile after
     * its map anim delay in whole ticks and hits whoever stands there on that tick.
     */
    private fun shadowWave(southEast: Boolean): Effect {
        val spot = if (southEast) "spotanim.vfx_shadow_wall_03" else "spotanim.vfx_shadow_wall_02"
        val visuals = FLOOR.map { (dx, dz) -> mapSpotanim(spot, spawnTile(dx, dz), delay = waveDelay(dx, dz, southEast)) }
        val fronts =
            FLOOR.map { (dx, dz) -> waveDelay(dx, dz, southEast) / CYCLES_PER_TICK }.distinct().sorted().map { step ->
                after(
                    step,
                    onEach(
                        playersIn(ARENA),
                        whenever(
                            Condition.Custom { yama, player -> player != null && waveStep(yama, player, southEast) == step },
                            waveFront(),
                        ),
                    ),
                )
            }
        return sequence(setVarn(HAZARD, STREAKS), *visuals.toTypedArray(), *fronts.toTypedArray())
    }

    fun bothAtOnce(): Effect = sequence(shadowWave(southEast = true), shadowWave(southEast = false))

    private fun bothCorners(): Effect = sequence(shadowWave(southEast = true), after(SECOND_WAVE_GAP, shadowWave(southEast = false)))

    private fun waveDelay(dx: Int, dz: Int, southEast: Boolean): Int =
        if (southEast) WAVE_SE_BASE + WAVE_STEP * (dz - dx) else WAVE_SW_BASE + WAVE_STEP * (dx + dz)

    private fun waveStep(yama: Npc, player: Player, southEast: Boolean): Int {
        val tile = offset(yama, player) ?: return -1
        if (tile !in FLOOR) return -1
        return waveDelay(tile.first, tile.second, southEast) / CYCLES_PER_TICK
    }

    private fun waveFront(): Effect =
        sequence(
            soundTo("synth.yama_shadow_wave_04"),
            whenever(
                SHADOW.immune,
                Effect.NoOp,
                sequence(
                    hit {
                        // UNVERIFIED: the range is fitted to the hits seen, not a known roll.
                        damage(Roll(WAVE_MIN..WAVE_MAX))
                        type(Typeless)
                        delay = 1
                        hazard()
                    },
                    disablePrayers(overheadsOnly = true),
                    message("You've been injured and can't use protection prayers!"),
                ),
            ),
        )

    /**
     * Some rows each get a fire running from one end to the other: it waits three ticks past the
     * row's end, then moves two tiles a tick. A player standing still where it burns is hit.
     */
    private fun fireStreaks(phaseTwo: Boolean): Effect {
        val rows =
            YamaArena.STREAK_ROWS.map { dz ->
                val east = fireStreak(dz, eastward = true)
                val west = fireStreak(dz, eastward = false)
                // UNVERIFIED: the row count is rolled per row; it averages the 6 to 10 rows seen.
                oneOf(List(STREAK_ROW_WEIGHT) { east } + List(STREAK_ROW_WEIGHT) { west } + List(if (phaseTwo) STREAK_SKIP_WEIGHT_TWO else STREAK_SKIP_WEIGHT) { Effect.NoOp })
            }
        return sequence(setVarn(HAZARD, WAVE), *rows.toTypedArray())
    }

    private fun fireStreak(dz: Int, eastward: Boolean): Effect {
        val xs = YamaArena.FLOOR_ROWS.filter { it.first == dz }.flatMap { it.second }
        val start =
            if (eastward) YamaArena.STREAK_EAST_START[dz] ?: (xs.min() - 1)
            else YamaArena.STREAK_WEST_START[dz] ?: (xs.max() + 1)
        val end = if (eastward) xs.max() else xs.min()
        val step = if (eastward) 1 else -1
        val length = (end - start) * step
        val ticks = buildList {
            repeat(STREAK_HOLD) { add(it to listOf(0 to STREAK_NEAR_DELAY)) }
            add(STREAK_HOLD to listOf(1 to STREAK_FAR_DELAY))
            var n = 2
            var tick = STREAK_HOLD + 1
            while (n <= length) {
                add(tick to listOfNotNull(n to STREAK_NEAR_DELAY, (n + 1).takeIf { it <= length }?.let { it to STREAK_FAR_DELAY }))
                n += 2
                tick++
            }
        }
        val effects =
            ticks.map { (tick, lit) ->
                val tiles = lit.map { (n, _) -> start + n * step }.toSet()
                val burn =
                    sequence(
                        *lit.map { (n, delay) -> mapSpotanim(STREAK_SPOT, spawnTile(start + n * step, dz), delay = delay) }
                            .toTypedArray(),
                        onEach(
                            playersIn(ARENA),
                            whenever(
                                Condition.Custom { yama, player ->
                                    player != null && player.cyclesWithoutMovement >= 1 && standsIn(yama, player, tiles, dz)
                                },
                                streakBurn(),
                            ),
                        ),
                    )
                if (tick == 0) burn else after(tick, burn)
            }
        return sequence(*effects.toTypedArray())
    }

    private fun standsIn(yama: Npc, player: Player, xs: Set<Int>, dz: Int): Boolean {
        val tile = offset(yama, player) ?: return false
        return tile.second == dz && tile.first in xs
    }

    // UNVERIFIED: no capture has a player standing in a streak; damage and bind are estimates.
    private fun streakBurn(): Effect =
        whenever(
            FIRE.immune,
            Effect.NoOp,
            sequence(
                hit {
                    damage(Fixed(STREAK_DAMAGE))
                    type(Typeless)
                    delay = 1
                    hazard()
                },
                freeze(STREAK_BIND),
            ),
        )

    private fun offset(yama: Npc, player: Player): Pair<Int, Int>? {
        val spawn = yama.spawnCoords
        if (player.coords.level != spawn.level) return null
        return (player.coords.x - spawn.x) to (player.coords.z - spawn.z)
    }

    private const val CYCLES_PER_TICK = 30
    private const val WAVE_SW_BASE = 375
    private const val WAVE_SE_BASE = 405
    private const val WAVE_STEP = 15
    private const val WAVE_MIN = 14
    private const val WAVE_MAX = 18

    private const val STREAK_SPOT = "spotanim.vfx_fire_wall_01"
    private const val STREAK_HOLD = 3
    private const val STREAK_NEAR_DELAY = 15
    private const val STREAK_FAR_DELAY = 30
    private const val STREAK_ROW_WEIGHT = 4
    private const val STREAK_SKIP_WEIGHT = 13
    private const val STREAK_SKIP_WEIGHT_TWO = 5
    private const val SECOND_WAVE_GAP = 4
    private const val STREAK_DAMAGE = 10
    private const val STREAK_BIND = 2
}

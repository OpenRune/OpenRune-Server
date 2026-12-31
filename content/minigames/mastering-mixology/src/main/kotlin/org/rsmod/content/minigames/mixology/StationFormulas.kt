package org.rsmod.content.minigames.mixology

import kotlin.math.max
import kotlin.math.min

internal enum class StationKind(val maxHits: Int, val windowTicks: Int) {
    Retort(maxHits = 0, windowTicks = 0),
    Agitator(maxHits = 2, windowTicks = 2),
    Alembic(maxHits = 1, windowTicks = 1),
}

internal data class StationState(
    val progress: Int,
    val hits: Int = 0,
    val cueProgress: Int = 0,
    val window: Int = 0,
    val retryIn: Int = 0,
    val retried: Boolean = false,
)

internal enum class StationOutcome {
    Plain,
    Click,
    Hit,
    Miss,
}

internal data class StationStep(
    val state: StationState,
    val xp: Int,
    val outcome: StationOutcome,
    val cue: Boolean,
    val finished: Boolean,
)

internal object StationFormulas {
    const val BAR_SPAN = 50
    const val BAR_TICK_TIME = 30
    const val ALEMBIC_CUE_PROGRESS = 4
    const val ALEMBIC_RETRY_TICKS = 6
    const val AGITATOR_CUE_MIN = 2
    const val AGITATOR_CUE_MAX = 5
    const val RETORT_CLICK_XP = 2
    const val HIT_XP = 14
    const val SECOND_HIT_XP = 2
    const val HIT_BONUS = 2
    const val MISS_PENALTY = 2

    fun total(level: Int): Int = max(1, 45 - level / 3)

    fun agitatorCueMax(total: Int): Int = min(AGITATOR_CUE_MAX, max(AGITATOR_CUE_MIN, total / 3))

    fun fill(progress: Int, total: Int): Int = progress * BAR_SPAN / total

    fun barTime(progress: Int, total: Int): Int = (total - progress) * BAR_TICK_TIME

    fun start(kind: StationKind, cueRoll: Int = 0): StationStep =
        when (kind) {
            StationKind.Retort ->
                StationStep(
                    state = StationState(progress = 1),
                    xp = RETORT_CLICK_XP,
                    outcome = StationOutcome.Click,
                    cue = false,
                    finished = false,
                )
            StationKind.Agitator ->
                StationStep(
                    state = StationState(progress = 0, cueProgress = cueRoll),
                    xp = 0,
                    outcome = StationOutcome.Plain,
                    cue = false,
                    finished = false,
                )
            StationKind.Alembic ->
                StationStep(
                    state = StationState(progress = 0, cueProgress = ALEMBIC_CUE_PROGRESS),
                    xp = 0,
                    outcome = StationOutcome.Plain,
                    cue = false,
                    finished = false,
                )
        }

    fun tick(kind: StationKind, state: StationState, total: Int, clicked: Boolean): StationStep {
        var progress = state.progress
        var hits = state.hits
        var xp = 0
        val outcome: StationOutcome
        val windowOpen = state.window > 0 && hits < kind.maxHits

        when {
            kind == StationKind.Retort -> {
                if (clicked) {
                    progress += 2
                    xp = RETORT_CLICK_XP
                    outcome = StationOutcome.Click
                } else {
                    progress += 1
                    outcome = StationOutcome.Plain
                }
            }
            clicked && windowOpen -> {
                hits++
                progress = min(total, progress + total / 3) + HIT_BONUS
                xp = if (kind == StationKind.Agitator && hits == 2) SECOND_HIT_XP else HIT_XP
                outcome = StationOutcome.Hit
            }
            clicked -> {
                progress = max(0, progress - MISS_PENALTY)
                outcome = StationOutcome.Miss
            }
            else -> {
                progress += 1
                outcome = StationOutcome.Plain
            }
        }
        progress = min(total, progress)

        var window = max(0, state.window - 1)
        var retryIn = state.retryIn
        var retried = state.retried
        var cueProgress = state.cueProgress
        var cue = false

        if (kind == StationKind.Alembic) {
            if (outcome == StationOutcome.Miss && hits == 0 && !retried) {
                retried = true
                retryIn = ALEMBIC_RETRY_TICKS
                cueProgress = 0
            } else if (retryIn > 0) {
                retryIn--
                if (retryIn == 0) cue = true
            }
        }

        if (cueProgress > 0 && progress >= cueProgress) {
            cueProgress = 0
            cue = true
        }
        if (cue) window = kind.windowTicks

        return StationStep(
            state = StationState(progress, hits, cueProgress, window, retryIn, retried),
            xp = xp,
            outcome = outcome,
            cue = cue,
            finished = progress >= total,
        )
    }
}

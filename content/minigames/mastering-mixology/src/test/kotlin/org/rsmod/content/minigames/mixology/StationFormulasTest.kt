package org.rsmod.content.minigames.mixology

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StationFormulasTest {
    private val total = 12

    private fun plain(kind: StationKind, step: StationStep, ticks: Int): StationStep {
        var current = step
        repeat(ticks) { current = StationFormulas.tick(kind, current.state, total, false) }
        return current
    }

    private fun click(kind: StationKind, step: StationStep): StationStep =
        StationFormulas.tick(kind, step.state, total, true)

    @Test
    fun `total ticks follow the current level`() {
        assertEquals(25, StationFormulas.total(60))
        assertEquals(20, StationFormulas.total(75))
        assertEquals(12, StationFormulas.total(99))
        assertEquals(12, StationFormulas.total(100))
    }

    @Test
    fun `fill is the proportion of the bar span`() {
        assertEquals(37, StationFormulas.fill(9, 12))
        assertEquals(12, StationFormulas.fill(3, 12))
        assertEquals(41, StationFormulas.fill(10, 12))
        assertEquals(25, StationFormulas.fill(10, 20))
        assertEquals(45, StationFormulas.fill(18, 20))
        assertEquals(50, StationFormulas.fill(20, 20))
        assertEquals(330, StationFormulas.barTime(1, 12))
        assertEquals(60, StationFormulas.barTime(10, 12))
    }

    @Test
    fun `agitator two hits finish the potion`() {
        var step = StationFormulas.start(StationKind.Agitator, cueRoll = 3)
        assertEquals(0, step.state.progress)
        step = plain(StationKind.Agitator, step, 2)
        assertEquals(2, step.state.progress)
        assertFalse(step.cue)
        step = plain(StationKind.Agitator, step, 1)
        assertEquals(3, step.state.progress)
        assertTrue(step.cue)

        step = click(StationKind.Agitator, step)
        assertEquals(StationOutcome.Hit, step.outcome)
        assertEquals(9, step.state.progress)
        assertEquals(14, step.xp)
        assertFalse(step.finished)

        step = click(StationKind.Agitator, step)
        assertEquals(StationOutcome.Hit, step.outcome)
        assertEquals(12, step.state.progress)
        assertEquals(2, step.xp)
        assertTrue(step.finished)
    }

    @Test
    fun `agitator click three ticks after the cue is a miss even after a hit`() {
        var step = StationFormulas.start(StationKind.Agitator, cueRoll = 2)
        step = plain(StationKind.Agitator, step, 2)
        assertTrue(step.cue)
        step = plain(StationKind.Agitator, step, 1)
        assertEquals(3, step.state.progress)
        step = click(StationKind.Agitator, step)
        assertEquals(StationOutcome.Hit, step.outcome)
        assertEquals(9, step.state.progress)

        step = click(StationKind.Agitator, step)
        assertEquals(StationOutcome.Miss, step.outcome)
        assertEquals(7, step.state.progress)
        assertEquals(0, step.xp)
    }

    @Test
    fun `agitator window closes after two ticks`() {
        var step = StationFormulas.start(StationKind.Agitator, cueRoll = 2)
        step = plain(StationKind.Agitator, step, 2)
        assertEquals(2, step.state.window)
        step = plain(StationKind.Agitator, step, 2)
        assertEquals(0, step.state.window)
    }

    @Test
    fun `alembic hit then plain ticks finish`() {
        var step = StationFormulas.start(StationKind.Alembic)
        step = plain(StationKind.Alembic, step, 3)
        assertFalse(step.cue)
        step = plain(StationKind.Alembic, step, 1)
        assertEquals(4, step.state.progress)
        assertTrue(step.cue)

        step = click(StationKind.Alembic, step)
        assertEquals(StationOutcome.Hit, step.outcome)
        assertEquals(10, step.state.progress)
        assertEquals(14, step.xp)
        step = plain(StationKind.Alembic, step, 1)
        assertEquals(11, step.state.progress)
        step = plain(StationKind.Alembic, step, 1)
        assertEquals(12, step.state.progress)
        assertTrue(step.finished)
    }

    @Test
    fun `alembic second click after its single hit is a miss`() {
        var step = StationFormulas.start(StationKind.Alembic)
        step = plain(StationKind.Alembic, step, 4)
        step = click(StationKind.Alembic, step)
        assertEquals(1, step.state.hits)
        step = click(StationKind.Alembic, step)
        assertEquals(StationOutcome.Miss, step.outcome)
        assertEquals(8, step.state.progress)
        assertEquals(0, step.state.retryIn)
    }

    @Test
    fun `alembic miss retries the cue six ticks later, once`() {
        var step = StationFormulas.start(StationKind.Alembic)
        step = plain(StationKind.Alembic, step, 5)
        assertEquals(5, step.state.progress)

        step = click(StationKind.Alembic, step)
        assertEquals(StationOutcome.Miss, step.outcome)
        assertEquals(3, step.state.progress)
        assertEquals(6, step.state.retryIn)
        assertTrue(step.state.retried)

        repeat(5) {
            step = plain(StationKind.Alembic, step, 1)
            assertFalse(step.cue)
        }
        step = plain(StationKind.Alembic, step, 1)
        assertTrue(step.cue)
        assertEquals(1, step.state.window)
        assertEquals(0, step.state.retryIn)

        step = plain(StationKind.Alembic, step, 1)
        step = click(StationKind.Alembic, step)
        assertEquals(StationOutcome.Miss, step.outcome)
        assertEquals(0, step.state.retryIn)
        repeat(8) {
            step = plain(StationKind.Alembic, step, 1)
            assertFalse(step.cue)
        }
    }

    @Test
    fun `alembic early miss disarms the original cue`() {
        var step = StationFormulas.start(StationKind.Alembic)
        step = plain(StationKind.Alembic, step, 3)
        assertEquals(3, step.state.progress)

        step = click(StationKind.Alembic, step)
        assertEquals(StationOutcome.Miss, step.outcome)
        assertEquals(1, step.state.progress)
        assertEquals(0, step.state.cueProgress)

        repeat(5) {
            step = plain(StationKind.Alembic, step, 1)
            assertFalse(step.cue)
        }
        step = plain(StationKind.Alembic, step, 1)
        assertTrue(step.cue)
    }

    @Test
    fun `agitator cue stays within the first third`() {
        assertEquals(4, StationFormulas.agitatorCueMax(StationFormulas.total(99)))
        assertEquals(5, StationFormulas.agitatorCueMax(StationFormulas.total(75)))
        assertEquals(5, StationFormulas.agitatorCueMax(StationFormulas.total(60)))
        assertEquals(2, StationFormulas.agitatorCueMax(5))

        val total = StationFormulas.total(99)
        val cue = StationFormulas.agitatorCueMax(total)
        assertTrue(cue * 3 <= total)
    }

    @Test
    fun `retort start adds one progress and two xp`() {
        val step = StationFormulas.start(StationKind.Retort)
        assertEquals(1, step.state.progress)
        assertEquals(2, step.xp)
    }

    @Test
    fun `retort click ticks add two, plain ticks add one`() {
        var step = StationFormulas.start(StationKind.Retort)
        step = click(StationKind.Retort, step)
        assertEquals(3, step.state.progress)
        assertEquals(2, step.xp)
        step = plain(StationKind.Retort, step, 1)
        assertEquals(4, step.state.progress)
        assertEquals(0, step.xp)
        step = plain(StationKind.Retort, step, 4)
        assertEquals(8, step.state.progress)
        step = click(StationKind.Retort, step)
        step = click(StationKind.Retort, step)
        assertEquals(12, step.state.progress)
        assertTrue(step.finished)
    }

    @Test
    fun `a miss never takes progress below zero`() {
        var step = StationFormulas.start(StationKind.Agitator, cueRoll = 5)
        step = plain(StationKind.Agitator, step, 1)
        assertEquals(1, step.state.progress)
        step = click(StationKind.Agitator, step)
        assertEquals(StationOutcome.Miss, step.outcome)
        assertEquals(0, step.state.progress)
    }

    @Test
    fun `a hit near the end is clamped to the total`() {
        val state = StationState(progress = 11, window = 2)
        val step = StationFormulas.tick(StationKind.Agitator, state, total, true)
        assertEquals(12, step.state.progress)
        assertTrue(step.finished)
    }
}

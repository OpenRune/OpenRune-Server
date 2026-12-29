package org.rsmod.content.minigames.roguesden

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DialPuzzleTest {
    /** The wiki shows a door right after its three turns. No other rule leads there in three. */
    @Test
    fun `turning a dial drags its neighbours the other way`() {
        val puzzle = DialPuzzle(ALL_UP)
        puzzle.turn(TOP_MIDDLE, clockwise = true)
        puzzle.turn(TOP_MIDDLE, clockwise = true)
        puzzle.turn(TOP_RIGHT, clockwise = false)

        assertEquals(listOf(2, 3, 1, 0, 2, 1, 0, 0, 0), List(DialPuzzle.DIALS, puzzle::get))
    }

    @Test
    fun `only the dials next to it move along`() {
        val moved = DialPuzzle(ALL_UP).turn(TOP_RIGHT, clockwise = true)
        assertEquals(
            listOf(
                DialPuzzle.Turn(TOP_MIDDLE, from = 0, clockwise = false),
                DialPuzzle.Turn(TOP_RIGHT, from = 0, clockwise = true),
                DialPuzzle.Turn(dial = 5, from = 0, clockwise = false),
            ),
            moved,
        )
        assertEquals(listOf(3, 1, 3), moved.map { it.to })
    }

    @Test
    fun `three turns never leave the door solved and undoing them opens it`() {
        val turns = (0 until DialPuzzle.DIALS).flatMap { listOf(it to true, it to false) }
        for (first in turns) for (second in turns) for (third in turns) {
            val puzzle = DialPuzzle(ALL_UP)
            val scramble = listOf(first, second, third)
            for ((dial, clockwise) in scramble) puzzle.turn(dial, clockwise)
            assertFalse(puzzle.solved, "$scramble")
            for ((dial, clockwise) in scramble.reversed()) puzzle.turn(dial, !clockwise)
            assertTrue(puzzle.solved, "$scramble")
        }
    }

    private companion object {
        const val TOP_MIDDLE = 1
        const val TOP_RIGHT = 2
        val ALL_UP = List(DialPuzzle.DIALS) { DialPuzzle.UP }
    }
}

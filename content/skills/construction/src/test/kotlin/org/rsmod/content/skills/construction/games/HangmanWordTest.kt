package org.rsmod.content.skills.construction.games

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HangmanWordTest {
    private val word = HangmanWord("DORGESHUUN")

    @Test
    fun `a guess with one wrong letter reveals nothing, a right one all of its letters`() {
        assertFalse(word.guess("RHUX"))
        assertEquals("__________", word.shown)

        assertTrue(word.guess("RHUN"))
        assertEquals("__R___HUUN", word.shown)
        assertEquals(0, word.mistakes)
    }

    @Test
    fun `every wrong pick is a mistake, a right one is not`() {
        repeat(2) { assertFalse(word.pick('A')) }

        "DORGESHUN".forEach(word::pick)
        assertTrue(word.isSolved)
        assertEquals(2, word.mistakes)
    }
}

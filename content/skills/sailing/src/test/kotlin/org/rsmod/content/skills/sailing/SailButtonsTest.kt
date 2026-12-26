package org.rsmod.content.skills.sailing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SailButtonsTest {
    @Test
    fun `the first button raises full sail from rest and otherwise stops`() {
        assertEquals(BoatMoveMode.Full, SailButtons.next(0, BoatMoveMode.Stopped))
        assertEquals(BoatMoveMode.Stopped, SailButtons.next(0, BoatMoveMode.Half))
        assertEquals(BoatMoveMode.Stopped, SailButtons.next(0, BoatMoveMode.Reverse))
    }

    @Test
    fun `the second button reverses from rest and lowers a step`() {
        assertEquals(BoatMoveMode.Reverse, SailButtons.next(1, BoatMoveMode.Stopped))
        assertEquals(BoatMoveMode.Half, SailButtons.next(1, BoatMoveMode.Full))
        assertEquals(BoatMoveMode.Stopped, SailButtons.next(1, BoatMoveMode.Half))
        assertNull(SailButtons.next(1, BoatMoveMode.Reverse))
    }

    @Test
    fun `the third button sets half sail from rest and raises a step`() {
        assertEquals(BoatMoveMode.Half, SailButtons.next(2, BoatMoveMode.Stopped))
        assertEquals(BoatMoveMode.Full, SailButtons.next(2, BoatMoveMode.Half))
        assertEquals(BoatMoveMode.Stopped, SailButtons.next(2, BoatMoveMode.Reverse))
        assertNull(SailButtons.next(2, BoatMoveMode.Full))
    }

    @Test
    fun `every sail change between rest, half and full has a sound`() {
        val modes = listOf(BoatMoveMode.Stopped, BoatMoveMode.Half, BoatMoveMode.Full)
        for (from in modes) for (to in modes) {
            if (from != to) {
                assert(SailButtons.sound(from, to) != null) { "$from -> $to" }
            }
        }
        assertNull(SailButtons.sound(BoatMoveMode.Stopped, BoatMoveMode.Reverse))
    }
}

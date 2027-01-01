package org.rsmod.content.skills.construction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PohRoomLimitTest {
    @Test
    fun `base limit holds until the first bonus level`() {
        for (level in 1..25) {
            assertEquals(24, PohRoomPlacement.roomLimit(level), "level $level")
        }
    }

    @Test
    fun `a room is gained at 26 and every sixth level through 92`() {
        val bonusLevels = listOf(26, 32, 38, 44, 50, 56, 62, 68, 74, 80, 86, 92)
        bonusLevels.forEachIndexed { index, level ->
            val expected = 25 + index
            assertEquals(expected, PohRoomPlacement.roomLimit(level), "level $level")
            assertEquals(expected, PohRoomPlacement.roomLimit(level + 1), "level ${level + 1}")
            assertEquals(expected - 1, PohRoomPlacement.roomLimit(level - 1), "level ${level - 1}")
        }
    }

    @Test
    fun `late bonuses land at 96 and 99 and cap at 38`() {
        assertEquals(36, PohRoomPlacement.roomLimit(92))
        assertEquals(36, PohRoomPlacement.roomLimit(95))
        assertEquals(37, PohRoomPlacement.roomLimit(96))
        assertEquals(37, PohRoomPlacement.roomLimit(98))
        assertEquals(38, PohRoomPlacement.roomLimit(99))
    }

    @Test
    fun `limit never decreases as level rises`() {
        for (level in 2..99) {
            val previous = PohRoomPlacement.roomLimit(level - 1)
            val current = PohRoomPlacement.roomLimit(level)
            assert(current >= previous) { "level $level dropped from $previous to $current" }
        }
    }
}

package org.rsmod.content.bosses.moons.blue

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BlueStormLanesTest {
    @Test
    fun `storms cross the whole arena and stop past the far edge`() {
        assertEquals((-6..11).map { 5 to it }, BlueStorms.lane(5, northward = true))
        assertEquals((10 downTo -7).map { -6 to it }, BlueStorms.lane(-6, northward = false))
    }

    @Test
    fun `lanes get shorter where the corners are cut off`() {
        assertEquals((-2..7).map { -10 to it }, BlueStorms.lane(-10, northward = true))
        assertEquals((7 downTo -4).map { 14 to it }, BlueStorms.lane(14, northward = false))
    }
}

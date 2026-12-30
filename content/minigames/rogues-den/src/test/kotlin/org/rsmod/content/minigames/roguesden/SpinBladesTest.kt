package org.rsmod.content.minigames.roguesden

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class SpinBladesTest {
    @Test
    fun `the blades take the corner like the recorded ones`() {
        val start = (0 until LAP_TICKS).first { SpinBlades.First.tileAt(it) == tile(3044, 5094) }
        val recorded =
            listOf(
                tile(3044, 5094),
                tile(3044, 5092),
                tile(3044, 5091),
                tile(3045, 5090),
                tile(3046, 5090),
                tile(3048, 5090),
                tile(3049, 5090),
                tile(3051, 5090),
                tile(3052, 5090),
                tile(3054, 5090),
                tile(3055, 5090),
                tile(3057, 5090),
                tile(3058, 5090),
            )
        assertEquals(recorded, recorded.indices.map { SpinBlades.First.tileAt(start + it) })
    }

    @Test
    fun `the second blade reaches every tile half a lap after the first`() {
        for (clock in 0 until LAP_TICKS) {
            assertEquals(
                SpinBlades.First.tileAt(clock + LAP_TICKS / 2),
                SpinBlades.Second.tileAt(clock),
            )
            assertEquals(
                SpinBlades.First.tileAt(clock),
                SpinBlades.First.tileAt(clock + LAP_TICKS),
            )
        }
    }

    @Test
    fun `nobody gets past a blade but the alcoves are safe`() {
        val corridor = (3044..3059).map { tile(it, 5090) } + (5090..5105).map { tile(3059, it) }
        for (tile in corridor) {
            val passes = (0 until LAP_TICKS).count { SpinBlades.First.sweeps(tile, it) }
            assertEquals(1, passes, "Passes over $tile")
        }
        val alcove = tile(3048, 5106)
        assertFalse((0 until LAP_TICKS).any { SpinBlades.First.sweeps(alcove, it) })
        assertTrue((0 until LAP_TICKS).any { SpinBlades.First.sweeps(tile(3048, 5105), it) })
    }

    private companion object {
        const val LAP_TICKS = 40

        fun tile(x: Int, z: Int) = CoordGrid(x, z, level = 1)
    }
}

package org.rsmod.content.bosses.vardorvis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class VardorvisPhasesTest {
    @Test
    fun `the awakened boss changes at the same shares of its doubled health`() {
        for ((hitpoints, axes, darts) in
            listOf(
                Triple(700, 1, 1),
                Triple(600, 2, 1),
                Triple(501, 2, 1),
                Triple(500, 2, 2),
                Triple(350, 3, 2),
                Triple(131, 3, 2),
                Triple(130, 3, 3),
            )) {
            val normal = hitpoints / 700.0
            val awakened = hitpoints * 2 / 1400.0
            assertEquals(axes, VardorvisAxes.count(normal, awakened = false) { false }, "$hitpoints")
            assertEquals(axes + 1, VardorvisAxes.count(awakened, awakened = true) { false })
            assertEquals(darts, VardorvisDash.count(normal), "$hitpoints")
            assertEquals(darts, VardorvisDash.count(awakened), "$hitpoints")
        }
    }

    @Test
    fun `axes come faster when enraged and always when awakened`() {
        assertEquals(13, VardorvisPace.axeInterval(0.34, awakened = false))
        assertEquals(8, VardorvisPace.axeInterval(0.33, awakened = false))
        assertEquals(8, VardorvisPace.axeInterval(1.0, awakened = true))
    }

    @Test
    fun `the bleed ticks every three ticks and two ticks after running`() {
        assertEquals(listOf(4, 7, 10, 13, 16), bleedTicks(emptyMap()))
        assertEquals(listOf(4, 7, 10, 13, 16), bleedTicks(mapOf(3 to 1, 12 to 1)))
        assertEquals(listOf(2, 4, 5, 7, 10, 12, 13, 16), bleedTicks(mapOf(0 to 2, 3 to 2, 10 to 2, 11 to 2)))
    }

    // The ticks after the axe hit that show damage, one after it is due. Players move after their
    // timers, so a step is seen on the next tick.
    private fun bleedTicks(moves: Map<Int, Int>): List<Int> {
        var tile = CoordGrid(1128, 3417)
        val bleed = VardorvisBleed(hitAt = 0, tile)
        return (1..VardorvisBleed.DURATION + 1)
            .filter { tick ->
                tile = tile.translateX(moves[tick - 1] ?: 0)
                bleed.isDue(tick, tile)
            }
            .map { it + 1 }
    }
}

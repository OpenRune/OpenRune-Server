package org.rsmod.content.quest.area.corsaircove

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CorsairCurseFightMathTest {
    @Test
    fun `ithoi spell projectile end time matches the captured flight`() {
        assertEquals(90, CorsairCurseFight.spellProjectileEndTime(51, 1))
        assertEquals(90, CorsairCurseFight.spellProjectileEndTime(51, 3))
        assertEquals(91, CorsairCurseFight.spellProjectileEndTime(51, 4))
        assertEquals(101, CorsairCurseFight.spellProjectileEndTime(51, 5))
        assertEquals(151, CorsairCurseFight.spellProjectileEndTime(51, 10))
    }

    @Test
    fun `curse drains five percent of current defence with a minimum of one`() {
        assertEquals(1, CorsairCurseFight.curseDrainAmount(1))
        assertEquals(1, CorsairCurseFight.curseDrainAmount(4))
        assertEquals(4, CorsairCurseFight.curseDrainAmount(99))
        assertEquals(5, CorsairCurseFight.curseDrainAmount(100))
        assertEquals(10, CorsairCurseFight.curseDrainAmount(200))
    }
}

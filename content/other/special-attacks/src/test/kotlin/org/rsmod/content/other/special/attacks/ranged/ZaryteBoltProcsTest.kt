package org.rsmod.content.other.special.attacks.ranged

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ZaryteBoltProcsTest {

    @Test
    fun `zaryte ruby proc is 22 percent of current hp capped at 110`() {
        assertEquals(66, ZaryteBoltProcs.rubyDamage(300, zaryte = true))
        assertEquals(110, ZaryteBoltProcs.rubyDamage(3400, zaryte = true))
    }

    @Test
    fun `plain ruby proc is 20 percent capped at 100`() {
        assertEquals(60, ZaryteBoltProcs.rubyDamage(300, zaryte = false))
        assertEquals(100, ZaryteBoltProcs.rubyDamage(3400, zaryte = false))
    }

    @Test
    fun `zaryte diamond raises the max hit to 126 percent`() {
        assertEquals(63, ZaryteBoltProcs.diamondMaxHit(50, zaryte = true))
        assertEquals(57, ZaryteBoltProcs.diamondMaxHit(50, zaryte = false))
    }

    @Test
    fun `evoke doubles accuracy not damage`() {
        assertEquals(2.0, ZaryteBoltProcs.EVOKE_ACCURACY_MULTIPLIER)
    }
}

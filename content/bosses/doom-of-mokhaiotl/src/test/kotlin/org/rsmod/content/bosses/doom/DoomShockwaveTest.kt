package org.rsmod.content.bosses.doom

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class DoomShockwaveTest {
    private val sw = CoordGrid(3200, 3200, 0)

    @Test
    fun `the shield covers its three by three and nothing else`() {
        for (dx in -1..3) {
            for (dz in -1..3) {
                assertEquals(dx in 0..2 && dz in 0..2, DoomShieldCover.covers(sw, sw.translate(dx, dz)))
            }
        }
    }

    @Test
    fun `a wave reads the tile the shield stood on before this tick's step`() {
        val cover = DoomShieldCover()
        cover.stoodAt(sw, tick = 10)
        assertEquals(sw.translate(1, 1), cover.at(present = sw.translate(1, 1), tick = 11))
        cover.stoodAt(sw.translate(1, 1), tick = 11)
        assertEquals(sw.translate(1, 1), cover.at(present = sw.translate(1, 1), tick = 11))
    }

    @Test
    fun `the last wave is still blocked on the tick the shield is removed`() {
        val cover = DoomShieldCover()
        cover.stoodAt(sw, tick = 14)
        val read = cover.at(present = null, tick = 14)
        assertEquals(sw, read)
        assertTrue(DoomShieldCover.covers(read!!, sw.translate(2, 0)))
        assertFalse(DoomShieldCover.covers(read, sw.translate(3, 0)))
        assertNull(cover.at(present = null, tick = 15))
    }

    @Test
    fun `second orb attacked before the area charge raises the shield at the charge`() {
        val orbs = DoomOrbPair<String>()
        orbs.commit("a")
        assertFalse(orbs.popped("a"))
        orbs.commit("b")
        assertEquals("b", orbs.charge())
        assertTrue(orbs.raised)
        assertFalse(orbs.popped("b"))
        assertNull(orbs.charge())
    }

    @Test
    fun `second orb popped before the area charge raises the shield at the charge`() {
        val orbs = DoomOrbPair<String>()
        orbs.commit("a")
        orbs.commit("b")
        assertFalse(orbs.popped("b"))
        assertFalse(orbs.raised)
        assertEquals("b", orbs.charge())
        assertTrue(orbs.raised)
        assertFalse(orbs.popped("b"))
    }

    @Test
    fun `second orb attacked after the area charge raises the shield when it pops`() {
        val orbs = DoomOrbPair<String>()
        orbs.commit("a")
        assertNull(orbs.charge())
        orbs.commit("b")
        assertFalse(orbs.raised)
        assertTrue(orbs.popped("b"))
        assertFalse(orbs.popped("b"))
    }

    @Test
    fun `one orb alone, the same orb twice or a third orb raise no shield`() {
        val orbs = DoomOrbPair<String>()
        orbs.commit("a")
        orbs.commit("a")
        assertNull(orbs.second)
        assertNull(orbs.charge())
        assertFalse(orbs.popped("a"))
        orbs.commit("b")
        orbs.commit("c")
        assertEquals("a", orbs.first)
        assertEquals("b", orbs.second)
        assertFalse(orbs.popped("c"))
        assertTrue(orbs.popped("b"))
    }

    @Test
    fun `the shield crawls on delves one and two and walks from three`() {
        assertEquals(listOf(1, 2), DoomDelve.LEVELS.filter { it.shieldCrawls }.map { it.level })
    }

    @Test
    fun `no shield yet means no cover`() {
        assertNull(DoomShieldCover().at(present = null, tick = 5))
    }
}

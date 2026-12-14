package org.rsmod.content.raids.tob.raid.nylocas

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NylocasWavesTest {
    @Test
    fun `every wave parses and has a gap before the next`() {
        val waves = NylocasWaves.WAVES
        assertTrue(waves.isNotEmpty())
        assertEquals(waves.size - 1, NylocasWaves.GAPS.size)
        assertEquals(waves.size - 1, NylocasWaves.ENTRY_GAPS.size)
    }

    @Test
    fun `a big aggressive upper entry with a support tile parses`() {
        val entry = NylocasWaves.parse("RA!^:SW")
        assertTrue(entry.big)
        assertTrue(entry.aggressive)
        assertTrue(entry.upper)
        assertEquals("SW", entry.support)
    }
}

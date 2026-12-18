package org.rsmod.content.areas.city.falador.npcs

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WysonMolePartsTest {
    @Test
    fun `immaculate skins are worth five nests`() {
        assertEquals(7, MoleParts(claws = 1, skins = 1, immaculate = 1).rolls)
        assertEquals(5, MoleParts(claws = 0, skins = 0, immaculate = 1).rolls)
        assertEquals(0, MoleParts(claws = 0, skins = 0, immaculate = 0).rolls)
    }
}

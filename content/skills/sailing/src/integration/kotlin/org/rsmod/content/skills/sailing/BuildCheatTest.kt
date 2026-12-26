package org.rsmod.content.skills.sailing

import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState

class BuildCheatTest {
    @Test
    fun GameTestState.`unlbuild unlocks every schematic, then puts them back`() = runGameTest {
        val varbit = LostSchematics.all.first().varbit
        assertEquals(0, player.vars[varbit])
        assertFalse(BuildCheat.isOn(player))
        assertTrue(BuildCheat.toggle(player))
        assertTrue(BuildCheat.isOn(player))
        assertTrue(LostSchematics.all.all { player.vars[it.varbit] >= 1 })
        assertFalse(BuildCheat.toggle(player))
        assertFalse(BuildCheat.isOn(player))
        assertEquals(0, player.vars[varbit])
    }
}

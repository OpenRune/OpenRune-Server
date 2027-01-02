package org.rsmod.content.bosses.moons.neypotzli

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.content.bosses.moons.neypotzli.MossLizardTrap.LizardRun
import org.rsmod.map.CoordGrid

class LizardRunTest {
    private val north = CoordGrid(1380, 9684)
    private val south = CoordGrid(1380, 9676)

    @Test
    fun `the east trap is the far one from the north and the near one from the south`() {
        val trap = CoordGrid(1382, 9679)
        val down = LizardRun(north, trap, exit = CoordGrid(1380, 9677))
        val up = LizardRun(south, trap, exit = CoordGrid(1380, 9683))

        assertEquals(listOf(CoordGrid(1380, 9683), CoordGrid(1382, 9681), trap), down.toTrap)
        assertEquals(listOf(CoordGrid(1380, 9677)), down.toExit)
        assertEquals(3 to 2, down.ticksToTrap to down.ticksToExit)

        assertEquals(listOf(CoordGrid(1380, 9677), trap), up.toTrap)
        assertEquals(listOf(CoordGrid(1382, 9681), CoordGrid(1380, 9683)), up.toExit)
        assertEquals(2 to 3, up.ticksToTrap to up.ticksToExit)
    }

    @Test
    fun `a lizard on the middle path is gone a tick sooner`() {
        val run = LizardRun(north, trap = CoordGrid(1380, 9680), exit = CoordGrid(1380, 9677))

        assertEquals(2 to 2, run.ticksToTrap to run.ticksToExit)
    }
}

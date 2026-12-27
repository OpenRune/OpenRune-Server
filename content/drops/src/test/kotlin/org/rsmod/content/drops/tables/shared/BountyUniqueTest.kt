package org.rsmod.content.drops.tables.shared

import dtx.core.ArgMap
import dtx.core.with
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.game.entity.Player

class BountyUniqueTest {
    @Test
    fun `a unique is twice as common while the bounty wants parts`() {
        val roll = rsPlayerPrerollTable { bountyUnique(350, "obj.bottled_storm") }.tableEntries.single()
        val player = Player()
        assertEquals(100.0 / 350, roll.chanceFor(player, ArgMap.Empty), 1e-9)
        assertEquals(100.0 / 175, roll.chanceFor(player, ArgMap(KillRollContext.activeBounty with true)), 1e-9)
    }
}

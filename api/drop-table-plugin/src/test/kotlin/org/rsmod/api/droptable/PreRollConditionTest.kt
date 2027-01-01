package org.rsmod.api.droptable

import dtx.rs.RSDropTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.entity.Player

class PreRollConditionTest {
    @Test
    fun `a pre-roll item the player cannot receive does not cost the main drop`() {
        val table =
            RSDropTable(
                tableIdentifier = "test",
                preRoll =
                    rsPlayerPrerollTable {
                        1 outOf 1 weight "obj.lunar_tiara" count 1 condition { false }
                    },
                mainTable = rsPlayerWeightedTable(total = 1) { 1 weight "obj.coins" count 1 },
            )

        assertEquals(listOf("obj.coins"), table.roll(Player()).toDropList().map { it.obj })
    }
}

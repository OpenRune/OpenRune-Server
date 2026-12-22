package org.rsmod.content.drops

import dtx.core.ArgMap
import dtx.core.with
import dtx.rs.RSDropTable
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.game.entity.Player

class SuperiorSlayerDropsTest {
    @Test
    fun `the unique table gets likelier with the slayer level`() {
        assertEquals(172, SuperiorSlayerDrops.uniqueTableRate(5))
        assertEquals(44, SuperiorSlayerDrops.uniqueTableRate(85))
        assertEquals(20, SuperiorSlayerDrops.uniqueTableRate(95))
    }

    @Test
    fun `extra item rolls leave the guaranteed and tertiary drops alone`() {
        val table =
            RSDropTable(
                tableIdentifier = "test",
                guaranteed = rsPlayerGuaranteedTable { "obj.bones" count 1 },
                preRoll = rsPlayerPrerollTable { 1 outOf 1 weight "obj.coins" count 1 },
                mainTable = rsPlayerWeightedTable { 1 weight "obj.lobster" count 1 },
                tertiaries = rsPlayerTertiaryTable { 1 outOf 1 weight "obj.tuna" count 1 },
            )
        val player = mockk<Player>(relaxed = true)

        val drops = table.roll(player, ArgMap(RSDropTable.ITEM_ROLLS with 3)).toDropList()

        assertEquals(
            mapOf("obj.bones" to 1, "obj.coins" to 3, "obj.lobster" to 3, "obj.tuna" to 1),
            drops.groupingBy { it.obj }.eachCount(),
        )
    }
}

package org.rsmod.api.droptable

import dtx.core.ArgMap
import dtx.core.Rollable
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.entity.Player

class DropConditionTest {
    @Test
    fun `a weighted drop whose condition fails leaves its weight to the others`() {
        val table = rsPlayerWeightedTable {
            1000 weight "obj.dragon_javelin_head" count 12 condition { false }
            1 weight "obj.coins" count 621 condition { true }
        }

        assertEquals(setOf(listOf("obj.coins")), List(50) { roll(table) }.toSet())
    }

    @Test
    fun `chance and guaranteed drops whose condition fails are not rolled`() {
        val tertiary = rsPlayerTertiaryTable {
            1 outOf 1 weight "obj.looting_bag" count 1 condition { false }
        }
        val guaranteed = rsPlayerGuaranteedTable {
            "obj.bones" count 1
            "obj.metal_key" count 1 condition { false }
        }

        assertEquals(emptyList<String>(), roll(tertiary))
        assertEquals(listOf("obj.bones"), roll(guaranteed))
    }

    private fun roll(table: Rollable<Player, DropRollItem>): List<String> =
        table.roll(mockk<Player>(relaxed = true), ArgMap()).toDropList().map { it.obj }
}

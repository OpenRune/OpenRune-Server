package org.rsmod.content.drops.tables.shared

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.core.with
import dtx.impl.chance.RateBoostChanceRollable
import dtx.rs.RSPreRollTable
import dtx.rs.RSWeightedTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.game.entity.Player

class SeaCreaturePreRollTest {
    private val player = Player()
    private val bounty = KillRollContext.activeBounty with true
    private val half = KillRollContext.damageShare with 0.5

    @Test
    fun `a bounty that wants parts raises the chance, and the damage share scales it`() {
        val table = rsPlayerPrerollTable { seaCreaturePreRoll(350, "obj.bottled_storm", bountyDenominator = 175) }
        assertEquals(100.0 / 350, chance(table, ArgMap.Empty), 1e-9)
        assertEquals(100.0 / 175, chance(table, ArgMap(bounty)), 1e-9)
        assertEquals(100.0 / 700, chance(table, ArgMap(half)), 1e-9)
        assertEquals(100.0 / 350, chance(table, ArgMap(bounty, half)), 1e-9)
    }

    @Test
    fun `a bounty that wants parts can give more of the drop`() {
        val table = rsPlayerPrerollTable { seaCreaturePreRoll(75, "obj.nails_dragon", 4..8, bountyCount = 7..11) }
        val roll = table.tableEntries.single()
        assertEquals(4..8, (roll.roll(player, ArgMap.Empty) as RollResult.Single).result.count)
        assertEquals(7..11, (roll.roll(player, ArgMap(bounty)) as RollResult.Single).result.count)
        assertEquals(100.0 / 75, chance(table, ArgMap(bounty)), 1e-9)
    }

    @Test
    fun `dragon materials are one roll, sheets and both keels from the same table`() {
        val table = rsPlayerPrerollTable { dragonMaterials(80, sheetWeight = 2) }
        assertEquals(100.0 / 80, chance(table, ArgMap.Empty), 1e-9)
        assertEquals(100.0 / 40, chance(table, ArgMap(bounty)), 1e-9)
        assertEquals(100.0 / 80, chance(table, ArgMap(bounty, half)), 1e-9)

        val materials = (table.tableEntries.single() as RateBoostChanceRollable).rollable as RSWeightedTable
        assertEquals(listOf(2.0, 1.0, 1.0), materials.tableEntries.map { it.weight })
        val rolled = List(2000) { (materials.roll(player, ArgMap.Empty).flatten() as RollResult.Single).result.obj }
        assertEquals(
            setOf("obj.dragon_sheet", "obj.sailing_boat_keel_part_dragon", "obj.sailing_boat_large_keel_part_dragon"),
            rolled.toSet(),
        )
    }

    private fun chance(table: RSPreRollTable<Player, DropRollItem>, args: ArgMap): Double =
        table.tableEntries.single().chanceFor(player, args)
}

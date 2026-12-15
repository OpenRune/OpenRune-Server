package org.rsmod.api.droptable

import dtx.core.ArgMap
import dtx.core.with
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.entity.Player

class ContributionCountTest {
    private val player = Player()

    @Test
    fun `scaled count is floored and never below one`() {
        val runes = DropRollItem("obj.firerune", 40000).copy(contributionCount = true)
        assertEquals(16000..16000, runes.scaledByContribution(0.4).count)
        assertEquals(1..1, runes.scaledByContribution(0.00001).count)
        assertEquals(40000..40000, runes.scaledByContribution(1.0).count)
    }

    @Test
    fun `unflagged item keeps its count`() {
        val pizza = DropRollItem("obj.pineapple_pizza", 3, 4)
        assertEquals(3..4, pizza.scaledByContribution(0.2).count)
    }

    @Test
    fun `weighted entry inside contributionCount scales by the roll share`() {
        val table =
            rsPlayerWeightedTable(total = 1) { contributionCount { 1 weight "obj.firerune" count 40000 } }
        assertEquals(10000..10000, rollOne(table, share = 0.25).count)
        assertEquals(40000..40000, rollOne(table, share = 1.0).count)
    }

    @Test
    fun `separate roll inside contributionCount scales by the roll share`() {
        val table =
            rsPlayerWeightedTable(total = 1) {
                1 weight "obj.bones" count 1
                contributionCount { 1 outOf 1 separate "obj.oathplate_shards" count 12 }
            }
        val drop = dtx.rs.RSDropTable(tableIdentifier = "test", mainTable = table)
        val args = ArgMap(KillRollContext.contribution with 0.5)
        val shards = drop.roll(player, args).toDropList().single { it.obj == "obj.oathplate_shards" }
        assertEquals(6..6, shards.count)
    }

    @Test
    fun `entry outside the scope ignores the share`() {
        val table = rsPlayerWeightedTable(total = 1) { 1 weight "obj.firerune" count 40000 }
        assertEquals(40000..40000, rollOne(table, share = 0.25).count)
    }

    private fun rollOne(table: dtx.rs.RSWeightedTable<Player, DropRollItem>, share: Double): DropRollItem =
        table.roll(player, ArgMap(KillRollContext.contribution with share)).toDropList().single()
}

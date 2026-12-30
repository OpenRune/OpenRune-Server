package org.rsmod.content.drops.tables.monsters

import dtx.core.ArgMap
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.toDropList
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class HobgoblinDropTableTest {
    @Test
    fun `trading sticks replace coins on Karamja without changing the pool`() {
        val rimmington = moneyRolls(CoordGrid(2905, 3290))
        val karamja = moneyRolls(CoordGrid(2780, 3040))

        assertEquals(mapOf("obj.coins" to 48), rimmington)
        assertEquals(mapOf("obj.village_trade_sticks" to 48), karamja)
    }

    private fun moneyRolls(spawn: CoordGrid): Map<String, Int> {
        val player = mockk<Player>(relaxed = true)
        val args =
            ArgMap().apply {
                this[KillRollContext.npc] =
                    mockk<Npc>(relaxed = true) { every { spawnCoords } returns spawn }
                this[KillRollContext.areaChecker] = mockk<AreaChecker>(relaxed = true)
            }
        val entries = hobgoblinUnarmedMainTable.selectEntries(player, args)
        assertEquals(128, entries.last().rangeEnd)
        return entries
            .mapNotNull { entry ->
                entry
                    .roll(player, args)
                    .toDropList()
                    .singleOrNull()
                    ?.takeIf { it.obj == "obj.coins" || it.obj == "obj.village_trade_sticks" }
                    ?.let { it.obj to entry.weight.toInt() }
            }.groupingBy { it.first }
            .fold(0) { sum, entry -> sum + entry.second }
    }
}

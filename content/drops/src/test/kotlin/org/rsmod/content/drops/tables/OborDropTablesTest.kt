package org.rsmod.content.drops.tables

import dtx.core.ArgMap
import dtx.rs.RSDropTable
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.toDropList
import org.rsmod.content.drops.tables.locs.oborChestDropTable
import org.rsmod.content.drops.tables.monsters.oborDropTable
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class OborDropTablesTest {
    private val player =
        mockk<Player>(relaxed = true) {
            every { members } returns false
            every { coords } returns LAIR
        }

    @Test
    fun `an account without the members flag still gets the members' drops`() {
        val kills = List(5_000) { oborDropTable.loot() }

        assertTrue(kills.all { kill -> kill.count { it.obj == "obj.giant_bones" } == 1 })
        val drops = kills.flatten()
        assertEquals(0, drops.count { it.obj == "obj.big_bones" })
        assertTrue(drops.any { it.obj == "obj.unidentified_guam" })
        val coins = drops.filter { it.obj == "obj.coins" }.map { it.count.first }.toSet()
        assertEquals(setOf(8, 15, 38, 52, 88), coins)
    }

    @Test
    fun `every chest holds an ensouled giant head without the members flag`() {
        repeat(500) {
            assertEquals(1, oborChestDropTable.loot().count { it.obj == "obj.arceuus_corpse_giant" })
        }
    }

    private fun RSDropTable<Player, DropRollItem>.loot(): List<DropRollItem> {
        val args =
            ArgMap().apply {
                this[KillRollContext.npc] =
                    mockk<Npc>(relaxed = true) { every { coords } returns LAIR }
                this[KillRollContext.areaChecker] = mockk<AreaChecker>(relaxed = true)
            }
        return roll(player, args).toDropList().filter { it.condition(player) }
    }

    private companion object {
        val LAIR = CoordGrid(3091, 9804)
    }
}

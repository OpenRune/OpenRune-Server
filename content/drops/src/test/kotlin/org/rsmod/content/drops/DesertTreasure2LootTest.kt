package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import dtx.core.Single
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.toDropList
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
class DesertTreasure2LootTest {
    @ParameterizedTest
    @CsvSource("0,0,195", "0,1,130", "1,0,195", "1,1,130")
    fun `only a perfect kill enlarges the loot`(awakened: Int, imperfect: Int, coal: Int) {
        val boss = Npc(ServerCacheManager.getNpc("npc.vardorvis")!!, CoordGrid(0))
        boss.vars["varn.awakened_state"] = awakened
        boss.vars["varn.dt2_imperfect_kill"] = imperfect
        val args = ArgMap().apply { this[KillRollContext.npc] = boss }

        val loot = dt2Drop("obj.cert_coal", regular = 130, perfect = 195).roll(Player(), args)

        assertEquals(coal..coal, loot.toDropList().single().count)
    }

    @Test
    fun `a hit on the unique table is the only drop`() {
        val table =
            dt2MainTable(
                uniqueOneIn = 1,
                unique = Single(DropRollItem("obj.chromium_ingot", 1)),
                orbOneIn = 1,
                tablet = "obj.vardorvis_tablet",
                quartz = "obj.blood_quartz",
                supplies = Single(DropRollItem("obj.anglerfish", 1)),
                standard = Single(DropRollItem("obj.cert_coal", 130)),
            )

        val loot = table.roll(Player(), ArgMap()).toDropList()

        assertEquals(listOf("obj.chromium_ingot"), loot.map(DropRollItem::obj))
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(242).close()
        }
    }
}

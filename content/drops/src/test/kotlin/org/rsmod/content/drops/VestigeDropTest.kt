package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import dev.openrune.types.InventoryServerType
import dtx.core.ArgMap
import dtx.rs.RSDropTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.toDropList
import org.rsmod.content.drops.tables.monsters.dukeSucellusDropTable
import org.rsmod.content.drops.tables.monsters.theLeviathanDropTable
import org.rsmod.content.drops.tables.monsters.theWhispererDropTable
import org.rsmod.content.drops.tables.monsters.vardorvisDropTable
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

@ResourceLock("ServerCacheManager")
class VestigeDropTest {
    enum class Boss(val vestige: String, val table: () -> RSDropTable<Player, DropRollItem>) {
        DukeSucellus("obj.magus_vestige", { dukeSucellusDropTable }),
        Leviathan("obj.venator_vestige", { theLeviathanDropTable }),
        Vardorvis("obj.ultor_vestige", { vardorvisDropTable }),
        Whisperer("obj.bellator_vestige", { theWhispererDropTable }),
    }

    @ParameterizedTest
    @EnumSource(Boss::class)
    fun `two gold rings come before the vestige`(boss: Boss) {
        val player = Player()
        player.worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14))
        val rolled =
            generateSequence { boss.table().roll(player, ArgMap()).toDropList() }
                .take(MAX_KILLS)
                .flatten()
                .map(DropRollItem::obj)
                .filter { it == boss.vestige || it == "obj.gold_ring" }
                .take(6)
                .toList()
        val cycle = listOf("obj.gold_ring", "obj.gold_ring", boss.vestige)
        assertEquals(cycle + cycle, rolled)
    }

    private companion object {
        const val MAX_KILLS = 50_000

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(242).close()
        }
    }
}

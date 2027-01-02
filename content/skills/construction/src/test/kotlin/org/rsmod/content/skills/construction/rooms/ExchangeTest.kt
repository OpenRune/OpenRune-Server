package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Isolated
class ExchangeTest {
    private val player = Player()
    private val inv = Inventory("inv.inv", 28).also { it.owner = player }

    @Test
    fun `a full backpack still swaps one thing for another, but only once`() {
        for (slot in inv.indices) inv.set(slot, InvObj(FILLER))
        inv.set(5, InvObj(CLAY))

        assertTrue(exchange(player, inv, listOf(some(CLAY)), listOf(some(TABLET))))
        assertFalse(exchange(player, inv, listOf(some(CLAY)), listOf(some(TABLET))))

        assertEquals(listOf(0, 1, 27), listOf(CLAY, TABLET, FILLER).map(inv::count))
    }

    @Test
    fun `nothing changes when a part is missing or the result has no room`() {
        inv.set(0, InvObj(CLAY))
        inv.set(1, InvObj(TABLET, Int.MAX_VALUE))
        for (slot in 2 until 28) inv.set(slot, InvObj(FILLER))
        val before = inv.objs.toList()

        assertFalse(exchange(player, inv, listOf(some(CLAY), some(KETTLE)), listOf(some(TABLET))))
        assertFalse(exchange(player, inv, listOf(some(CLAY)), listOf(some(TABLET))))
        assertFalse(exchange(player, inv, listOf(some(CLAY)), listOf(some(KETTLE, 2))))

        assertEquals(before, inv.objs.toList())
    }

    private companion object {
        const val CLAY = "obj.softclay"
        const val TABLET = "obj.poh_tablet_varrockteleport"
        const val KETTLE = "obj.poh_kettle_boiled"
        const val FILLER = "obj.beer"

        @JvmStatic
        @BeforeAll
        fun installTransactions() {
            ServerCacheManager.init(240).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}

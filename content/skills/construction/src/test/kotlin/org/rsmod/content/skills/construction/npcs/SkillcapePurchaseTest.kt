package org.rsmod.content.skills.construction.npcs

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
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
class SkillcapePurchaseTest {
    @Test
    fun `cape, hood and coins change hands together or not at all`() {
        assertEquals(listOf(1, 1, 1_000), purchase(coins = 100_000, freeSlots = 2))
        assertEquals(listOf(0, 0, 100_000), purchase(coins = 100_000, freeSlots = 1))
        assertEquals(listOf(0, 0, 98_999), purchase(coins = 98_999, freeSlots = 2))
    }

    private fun purchase(coins: Int, freeSlots: Int): List<Int> {
        val player = Player()
        val inv = Inventory("inv.inv", 28).also { it.owner = player }
        inv.set(0, InvObj("obj.coins", coins))
        for (slot in 1 until 28 - freeSlots) inv.set(slot, InvObj("obj.beer"))
        buySkillcape(player, inv)
        return listOf("obj.skillcape_construction", "obj.skillcape_construction_hood", "obj.coins")
            .map(inv::count)
    }

    private companion object {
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

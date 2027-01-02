package org.rsmod.content.skills.construction.games

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.content.skills.construction.PohVars.pohPrizeCoins
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Isolated
class PrizeChestTest {
    private val host = Player()
    private val winner = Player()
    private val hostInv = Inventory("inv.inv", 28).also { it.owner = host }
    private val winnerInv = Inventory("inv.inv", 28).also { it.owner = winner }

    @Test
    fun `the winner draws exactly what the host put in, once`() {
        hostInv.set(0, InvObj(COINS, 30_000))
        winnerInv.set(0, InvObj(KEY))
        for (slot in 1 until 28) winnerInv.set(slot, InvObj(FILLER))

        assertTrue(depositPrize(host, hostInv, 12_000, LIMIT))
        assertTrue(drawPrize(winner, winnerInv, host))

        assertEquals(listOf(18_000, 12_000), listOf(hostInv, winnerInv).map { it.count(COINS) })
        assertEquals(0, winnerInv.count(KEY))
        winnerInv.set(1, InvObj(KEY))
        assertFalse(drawPrize(winner, winnerInv, host))
        assertEquals(1, winnerInv.count(KEY))
    }

    @Test
    fun `a deposit past the limit or the purse takes nothing`() {
        hostInv.set(0, InvObj(COINS, 25_000))

        assertFalse(depositPrize(host, hostInv, LIMIT + 1, LIMIT))
        assertTrue(depositPrize(host, hostInv, LIMIT, LIMIT))
        assertFalse(depositPrize(host, hostInv, 1, LIMIT))
        assertFalse(depositPrize(host, hostInv, 6_000, limit = 100_000))
        assertFalse(depositPrize(host, hostInv, -5, limit = 100_000))

        assertEquals(listOf(5_000, LIMIT), listOf(hostInv.count(COINS), host.pohPrizeCoins))
    }

    @Test
    fun `a prize that does not fit stays in the chest and leaves the key`() {
        host.pohPrizeCoins = 12_000
        winnerInv.set(0, InvObj(KEY))
        winnerInv.set(1, InvObj(COINS, Int.MAX_VALUE - 1))

        assertFalse(drawPrize(winner, winnerInv, host))

        assertEquals(12_000, host.pohPrizeCoins)
        assertEquals(1, winnerInv.count(KEY))
        assertEquals(Int.MAX_VALUE - 1, winnerInv.count(COINS))
    }

    private companion object {
        const val LIMIT = 20_000
        const val COINS = "obj.coins"
        const val KEY = "obj.poh_prize_key"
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

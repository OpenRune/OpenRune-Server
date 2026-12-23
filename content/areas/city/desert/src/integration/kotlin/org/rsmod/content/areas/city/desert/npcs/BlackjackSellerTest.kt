package org.rsmod.content.areas.city.desert.npcs

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.areas.city.desert.npcs.BlackjackSeller.Companion.BLACKJACK
import org.rsmod.content.areas.city.desert.npcs.BlackjackSeller.Companion.PRICE
import org.rsmod.content.areas.city.desert.npcs.BlackjackSeller.Sale
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class BlackjackSellerTest {
    @Test
    fun GameTestState.`a sale swaps exactly the price for one blackjack`() = runGameTest {
        player.clearAllInvs()
        player.inv[0] = InvObj("obj.coins", PRICE * 2 - 1)

        assertEquals(Sale.Sold, BlackjackSeller.sell(player))
        assertEquals(PRICE - 1, player.inv.count("obj.coins"))
        assertEquals(1, player.inv.count(BLACKJACK))

        assertEquals(Sale.NoCoins, BlackjackSeller.sell(player))
        assertEquals(PRICE - 1, player.inv.count("obj.coins"))
        assertEquals(1, player.inv.count(BLACKJACK))
    }

    @Test
    fun GameTestState.`a full pack keeps its coins`() = runGameTest {
        player.clearAllInvs()
        player.inv[0] = InvObj("obj.coins", PRICE + 1)
        for (slot in 1 until player.inv.size) player.inv[slot] = InvObj("obj.bronze_dagger", 1)

        assertEquals(Sale.NoSpace, BlackjackSeller.sell(player))
        assertEquals(PRICE + 1, player.inv.count("obj.coins"))
        assertEquals(0, player.inv.count(BLACKJACK))
    }
}

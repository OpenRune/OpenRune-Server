package org.rsmod.content.areas.city.varrock.npcs

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class RingsOfForgingTest : VarrockTradeTest() {
    @Test
    fun `swaps each ruby ring and its fee for a ring of forging`() {
        val player = player(coins = 1_000, rubyRings = 3)
        assertEquals(2, RingsOfForging.enchant(player, 2))
        player.assertHolds(coins = 500, rubyRings = 1, forgingRings = 2)
    }

    @Test
    fun `never enchants more than the rings or coins held`() {
        val fewRings = player(coins = 10_000, rubyRings = 3)
        assertEquals(3, RingsOfForging.enchant(fewRings, Int.MAX_VALUE))
        fewRings.assertHolds(coins = 9_250, rubyRings = 0, forgingRings = 3)

        val fewCoins = player(coins = 749, rubyRings = 27)
        assertEquals(2, RingsOfForging.enchant(fewCoins, 27))
        fewCoins.assertHolds(coins = 249, rubyRings = 25, forgingRings = 2)
    }

    @Test
    fun `changes nothing without a request, a ring or the fee`() {
        val player = player(coins = 249, rubyRings = 1)
        assertEquals(0, RingsOfForging.enchant(player, 1))
        assertEquals(0, RingsOfForging.enchant(player, 0))
        player.assertHolds(coins = 249, rubyRings = 1, forgingRings = 0)

        val ringless = player(coins = 1_000, rubyRings = 0)
        assertEquals(0, RingsOfForging.enchant(ringless, 1))
        ringless.assertHolds(coins = 1_000, rubyRings = 0, forgingRings = 0)
    }

    private fun player(coins: Int, rubyRings: Int): Player =
        player().apply {
            inv.set(0, InvObj("obj.coins", coins))
            for (slot in 1..rubyRings) inv.set(slot, InvObj("obj.ruby_ring"))
        }

    private fun Player.assertHolds(coins: Int, rubyRings: Int, forgingRings: Int) {
        assertEquals(coins, inv.count("obj.coins"))
        assertEquals(rubyRings, inv.count("obj.ruby_ring"))
        assertEquals(forgingRings, inv.count("obj.ring_of_forging"))
        assertEquals(1 + rubyRings + forgingRings, inv.occupiedSpace())
    }
}

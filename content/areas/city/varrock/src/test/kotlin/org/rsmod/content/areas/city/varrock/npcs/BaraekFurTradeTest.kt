package org.rsmod.content.areas.city.varrock.npcs

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BaraekFurTradeTest : VarrockTradeTest() {
    @Test
    fun `buying a fur swaps the coins for one fur`() {
        val player = player()
        player.inv.set(0, InvObj(COINS, 25))

        assertTrue(BaraekFurTrade.buy(player, 20))

        assertEquals(5, player.inv.count(COINS))
        assertEquals(1, player.inv.count(BEAR_FUR))
    }

    @Test
    fun `buying without enough coins changes nothing`() {
        val player = player()
        player.inv.set(0, InvObj(COINS, 17))
        var dropped = 0

        assertFalse(BaraekFurTrade.buy(player, 18) { dropped++ })

        assertEquals(17, player.inv.count(COINS))
        assertEquals(0, player.inv.count(BEAR_FUR))
        assertEquals(0, dropped)
    }

    @Test
    fun `a full inventory drops exactly one fur after taking the coins`() {
        val player = player()
        player.inv.set(0, InvObj(COINS, 50))
        for (slot in 1 until INV_SIZE) player.inv.set(slot, InvObj(BEAR_FUR, 1))
        var dropped = 0

        assertTrue(BaraekFurTrade.buy(player, 20) { dropped++ })

        assertEquals(30, player.inv.count(COINS))
        assertEquals(INV_SIZE - 1, player.inv.count(BEAR_FUR))
        assertEquals(1, dropped)
    }

    @Test
    fun `selling furs pays for each one`() {
        val player = player()
        player.inv.set(0, InvObj(BEAR_FUR, 1))
        player.inv.set(1, InvObj(BEAR_FUR, 1))
        player.inv.set(2, InvObj(WEREWOLF_FUR, 1))

        assertEquals(3, BaraekFurTrade.sellAll(player, listOf(BEAR_FUR, WEREWOLF_FUR), 12))

        assertEquals(36, player.inv.count(COINS))
        assertEquals(0, player.inv.count(BEAR_FUR))
        assertEquals(0, player.inv.count(WEREWOLF_FUR))
    }

    @Test
    fun `selling stops before the coin stack overflows`() {
        val player = player()
        player.inv.set(0, InvObj(COINS, Int.MAX_VALUE - 130))
        player.inv.set(1, InvObj(GREY_WOLF_FUR, 1))
        player.inv.set(2, InvObj(GREY_WOLF_FUR, 1))

        assertEquals(1, BaraekFurTrade.sellAll(player, listOf(GREY_WOLF_FUR), 120))

        assertEquals(Int.MAX_VALUE - 10, player.inv.count(COINS))
        assertEquals(1, player.inv.count(GREY_WOLF_FUR))
    }

    private companion object {
        const val INV_SIZE = 28
        const val COINS = "obj.coins"
        const val BEAR_FUR = "obj.fur"
        const val WEREWOLF_FUR = "obj.werewolve_fur"
        const val GREY_WOLF_FUR = "obj.grey_wolf_fur"
    }
}

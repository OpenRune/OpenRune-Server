package org.rsmod.content.areas.city.kandarin.npcs

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.areas.city.kandarin.npcs.TindelMarchant.Companion.COINS
import org.rsmod.content.areas.city.kandarin.npcs.TindelMarchant.Companion.FEE
import org.rsmod.content.areas.city.kandarin.npcs.TindelMarchant.Companion.RUSTY_SWORD
import org.rsmod.content.areas.city.kandarin.npcs.TindelMarchant.Find
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class TindelMarchantTest {
    @Test
    fun GameTestState.`each find takes one sword and the fee, once`() = runGameTest {
        val sword = Find.Sword("obj.iron_longsword", "a long sword")
        for ((find, coins, swords) in
            listOf(
                Triple(sword, FEE, 1),
                Triple(Find.Junk, FEE, 0),
                Triple(Find.Antique, FEE + OFFER, 0),
            )) {
            player.clearAllInvs()
            player.inv[0] = InvObj(COINS, FEE * 2)
            player.inv[1] = InvObj(RUSTY_SWORD, 1)

            assertTrue(TindelMarchant.settle(player, find, OFFER))
            assertEquals(coins, player.inv.count(COINS))
            assertEquals(0, player.inv.count(RUSTY_SWORD))
            assertEquals(swords, player.inv.count(sword.obj))

            assertFalse(TindelMarchant.settle(player, find, OFFER))
            assertEquals(coins, player.inv.count(COINS))
            assertEquals(swords, player.inv.count(sword.obj))
        }
    }

    @Test
    fun GameTestState.`an antique that would overflow the coins changes nothing`() = runGameTest {
        player.clearAllInvs()
        player.inv[0] = InvObj(COINS, Int.MAX_VALUE)
        player.inv[1] = InvObj(RUSTY_SWORD, 1)

        assertFalse(TindelMarchant.settle(player, Find.Antique, OFFER))
        assertEquals(Int.MAX_VALUE, player.inv.count(COINS))
        assertEquals(1, player.inv.count(RUSTY_SWORD))
    }

    private companion object {
        const val OFFER = 1500
    }
}

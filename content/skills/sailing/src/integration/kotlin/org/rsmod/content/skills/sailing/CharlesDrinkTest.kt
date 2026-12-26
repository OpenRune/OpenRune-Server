package org.rsmod.content.skills.sailing

import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.sailing.scripts.buyCharlesDrink
import org.rsmod.game.inv.InvObj

class CharlesDrinkTest {
    @Test
    fun GameTestState.`a full pack paying with its last coins gets the glass in their slot`() = runGameTest {
        player.fillInv()
        player.inv[0] = InvObj("obj.coins", 300)
        assertTrue(player.buyCharlesDrink("obj.kraken_ink_stout", 1, 300))
        assertEquals(0, player.inv.count("obj.coins"))
        assertEquals(1, player.inv.count("obj.kraken_ink_stout"))
    }

    @Test
    fun GameTestState.`no room for the glass keeps every coin`() = runGameTest {
        player.fillInv()
        player.inv[0] = InvObj("obj.coins", 600)
        assertFalse(player.buyCharlesDrink("obj.kraken_ink_stout", 1, 300))
        assertEquals(600, player.inv.count("obj.coins"))
        assertEquals(0, player.inv.count("obj.kraken_ink_stout"))
    }

    @Test
    fun GameTestState.`a keg that would overflow the noted stack takes nothing`() = runGameTest {
        player.clearInv()
        player.inv[0] = InvObj("obj.coins", 7_500)
        player.inv[1] = InvObj("obj.cert_kraken_ink_stout", Int.MAX_VALUE - 10)
        assertFalse(player.buyCharlesDrink("obj.cert_kraken_ink_stout", 25, 7_500))
        assertEquals(7_500, player.inv.count("obj.coins"))
        assertEquals(Int.MAX_VALUE - 10, player.inv.count("obj.cert_kraken_ink_stout"))
    }
}

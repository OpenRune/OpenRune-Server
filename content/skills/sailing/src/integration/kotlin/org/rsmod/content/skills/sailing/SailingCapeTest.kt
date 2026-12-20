package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.sailing.scripts.buySailingCape
import org.rsmod.game.inv.InvObj

class SailingCapeTest {
    @Test
    fun GameTestState.`exactly 99,000 coins and one free slot buys the cape and hood`() = runGameTest {
        val coins = "obj.coins".asRSCM(RSCMType.OBJ)
        player.fillInv()
        player.inv[0] = InvObj(coins, 99_000)
        player.inv[1] = null
        assertTrue(player.buySailingCape(trimmed = false))
        assertEquals(0, player.inv.count("obj.coins"))
        assertEquals(1, player.inv.count("obj.skillcape_sailing"))
        assertEquals(1, player.inv.count("obj.skillcape_sailing_hood"))
    }

    @Test
    fun GameTestState.`a full pack keeps its coins when the cape and hood can't fit`() = runGameTest {
        val coins = "obj.coins".asRSCM(RSCMType.OBJ)
        player.fillInv()
        player.inv[0] = InvObj(coins, 100_000)
        assertFalse(player.buySailingCape(trimmed = false))
        assertEquals(100_000, player.inv.count("obj.coins"))
        assertEquals(0, player.inv.count("obj.skillcape_sailing"))
    }
}

package org.rsmod.content.areas.city.lumbridge.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class SwampCandleSaleTest {
    @Test
    fun GameTestState.`full pack with leftover coins preserves every item`() = runGameTest {
        prepareInventory(coins = 1001, full = true)
        val before = player.inv.indices.map { player.inv[it] }
        var bought = true
        player.withProtectedAccess { bought = buySwampCandle() }
        assertFalse(bought)
        assertEquals(before, player.inv.indices.map { player.inv[it] })
    }

    @Test
    fun GameTestState.`exact payment frees the last slot for a candle`() = runGameTest {
        prepareInventory(coins = 1000, full = true)
        player.withProtectedAccess { assertTrue(buySwampCandle()) }
        assertEquals(0, player.inv.count("obj.coins"))
        assertEquals(1, player.inv.count("obj.lit_candle"))
        assertEquals(27, player.inv.count("obj.beer"))
        var boughtAgain = true
        player.withProtectedAccess { boughtAgain = buySwampCandle() }
        assertFalse(boughtAgain)
        assertEquals(1, player.inv.count("obj.lit_candle"))
    }

    @Test
    fun GameTestState.`free space buys one candle and retains change`() = runGameTest {
        prepareInventory(coins = Int.MAX_VALUE, full = false)
        player.withProtectedAccess { assertTrue(buySwampCandle()) }
        assertEquals(Int.MAX_VALUE - 1000, player.inv.count("obj.coins"))
        assertEquals(1, player.inv.count("obj.lit_candle"))
    }

    @Test
    fun GameTestState.`insufficient coins cannot buy a candle`() = runGameTest {
        prepareInventory(coins = 999, full = false)
        var bought = true
        player.withProtectedAccess { bought = buySwampCandle() }
        assertFalse(bought)
        assertEquals(999, player.inv.count("obj.coins"))
        assertEquals(0, player.inv.count("obj.lit_candle"))
    }

    private fun GameTestScope.prepareInventory(coins: Int, full: Boolean) {
        player.clearInv()
        player.inv.set(0, InvObj("obj.coins".asRSCM(RSCMType.OBJ), coins))
        if (full) {
            for (slot in 1 until player.inv.size) {
                player.inv.set(slot, InvObj("obj.beer".asRSCM(RSCMType.OBJ), 1))
            }
        }
    }
}

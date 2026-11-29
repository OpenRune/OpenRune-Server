package org.rsmod.content.quest.area.alkharid.princealirescue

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

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class LostKeyTest {
    @Test
    fun GameTestState.`the fee buys exactly one key`() =
        runGameTest {
            player.clearInv()
            player.inv[0] = obj(COINS, 100)
            var bought = false
            player.withProtectedAccess { bought = buyLostKey() }
            assertTrue(bought)
            assertEquals(85, player.inv.count(COINS))
            assertEquals(1, player.inv.count(KEY))
        }

    @Test
    fun GameTestState.`a full pack keeps the coins and gets no key`() =
        runGameTest {
            player.clearInv()
            player.inv[0] = obj(COINS, 100)
            fillAllBut(freeSlots = 0)
            var bought = true
            player.withProtectedAccess { bought = buyLostKey() }
            assertFalse(bought)
            assertEquals(100, player.inv.count(COINS))
            assertEquals(0, player.inv.count(KEY))
        }

    @Test
    fun GameTestState.`paying the last coins frees their slot for the key`() =
        runGameTest {
            player.clearInv()
            player.inv[0] = obj(COINS, 15)
            fillAllBut(freeSlots = 0)
            var bought = false
            player.withProtectedAccess { bought = buyLostKey() }
            assertTrue(bought)
            assertEquals(0, player.inv.count(COINS))
            assertEquals(1, player.inv.count(KEY))
        }

    @Test
    fun GameTestState.`too few coins buy nothing`() =
        runGameTest {
            player.clearInv()
            player.inv[0] = obj(COINS, 14)
            var bought = true
            player.withProtectedAccess { bought = buyLostKey() }
            assertFalse(bought)
            assertEquals(14, player.inv.count(COINS))
            assertEquals(0, player.inv.count(KEY))
        }

    @Test
    fun GameTestState.`a maximum stack loses exactly the fee`() =
        runGameTest {
            player.clearInv()
            player.inv[0] = obj(COINS, Int.MAX_VALUE)
            var bought = false
            player.withProtectedAccess { bought = buyLostKey() }
            assertTrue(bought)
            assertEquals(Int.MAX_VALUE - 15, player.inv.count(COINS))
            assertEquals(1, player.inv.count(KEY))
        }

    private fun obj(name: String, count: Int) = InvObj(name.asRSCM(RSCMType.OBJ), count)

    private fun GameTestScope.fillAllBut(freeSlots: Int) {
        for (slot in 0 until player.inv.size) {
            if (player.inv[slot] == null) {
                player.inv[slot] = obj(FILLER, 1)
            }
        }
        var freed = 0
        for (slot in player.inv.size - 1 downTo 0) {
            if (freed == freeSlots) break
            if (player.inv[slot]?.id == FILLER.asRSCM(RSCMType.OBJ)) {
                player.inv[slot] = null
                freed++
            }
        }
    }

    private companion object {
        const val COINS = "obj.coins"
        const val KEY = "obj.princeskey"
        const val FILLER = "obj.beer"
    }
}

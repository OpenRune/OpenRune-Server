package org.rsmod.content.areas.wilderness.ferox

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class AndrosMaiTest {
    @Test
    fun GameTestState.`a full inventory swaps both parts and the fee for one chainmace`() =
        runAndrosTest { andros ->
            carry(InvObj(COINS, 600_000), InvObj(CHAINMACE), InvObj(CLAWS), *logs(25))
            assertTrue(combine(andros))
            assertCarried(coins = 100_000, chainmaces = 0, claws = 0, ursine = 1)
            assertFalse(combine(andros))
            assertCarried(coins = 100_000, chainmaces = 0, claws = 0, ursine = 1)
            assertEquals(25, player.inv.count("obj.logs"))
        }

    @Test
    fun GameTestState.`nothing is taken when a part or some of the fee is missing`() =
        runAndrosTest { andros ->
            carry(InvObj(COINS, 500_000), InvObj(CHAINMACE))
            assertFalse(combine(andros))
            assertCarried(coins = 500_000, chainmaces = 1, claws = 0, ursine = 0)

            carry(InvObj(COINS, 499_999), InvObj(CHAINMACE), InvObj(CLAWS))
            assertFalse(combine(andros))
            assertCarried(coins = 499_999, chainmaces = 1, claws = 1, ursine = 0)
        }

    private fun GameTestScope.assertCarried(coins: Int, chainmaces: Int, claws: Int, ursine: Int) {
        val carried = listOf(COINS, CHAINMACE, CLAWS, URSINE).map(player.inv::count)
        assertEquals(listOf(coins, chainmaces, claws, ursine), carried)
    }

    private fun GameTestState.runAndrosTest(block: GameTestScope.(AndrosMai) -> Unit) =
        runInjectedGameTest(
            AndrosMai::class,
            PlayerItemStorageModule(),
            InvTransactionsScript::class,
            AndrosMai::class,
            testBody = block,
        )

    private fun GameTestScope.combine(andros: AndrosMai): Boolean {
        var combined = false
        player.ifClose()
        advance(ticks = 1)
        player.withProtectedAccess { combined = with(andros) { player.combine() } }
        advance(ticks = 1)
        return combined
    }

    private fun logs(count: Int) = Array(count) { InvObj("obj.logs") }

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        for ((slot, obj) in objs.withIndex()) player.inv[slot] = obj
    }

    private companion object {
        const val COINS = "obj.coins"
        const val CHAINMACE = "obj.wild_cave_chainmace_uncharged"
        const val CLAWS = "obj.wbr_callisto_claws"
        const val URSINE = "obj.wild_cave_ursine_uncharged"
    }
}

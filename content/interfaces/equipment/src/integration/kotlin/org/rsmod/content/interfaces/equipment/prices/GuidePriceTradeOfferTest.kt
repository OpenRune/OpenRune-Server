package org.rsmod.content.interfaces.equipment.prices

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.api.invtx.set

// Transactions share a static slot buffer that is only safe on one thread, like the game loop.
@Execution(ExecutionMode.SAME_THREAD)
class GuidePriceTradeOfferTest {
    @Test
    fun GameTestState.`opening the checker returns a kept trade offer`() = checker { offer ->
        offer.set(3, InvObj(DAGGER))
        openChecker()
        assertModalOpen(MAIN)
        assertTrue(offer.isEmpty())
        assertEquals(1, player.inv.count(DAGGER))
    }

    @Test
    fun GameTestState.`the checker stays closed until a kept trade offer fits`() = checker { offer ->
        for (slot in 1 until player.inv.size) {
            player.inv.set(slot, InvObj(SWORD))
        }
        offer.set(0, InvObj(DAGGER))
        offer.set(1, InvObj(DAGGER))
        openChecker()
        assertModalNotOpen(MAIN)
        assertMessageSent("You don't have enough inventory space to take back all of your trade offer.")
        assertEquals(1, player.inv.count(DAGGER))
        assertEquals(1, offer.count(DAGGER))

        player.inv.set(1, null)
        openChecker()
        assertModalOpen(MAIN)
        assertTrue(offer.isEmpty())
        assertEquals(2, player.inv.count(DAGGER))
        assertEquals(26, player.inv.count(SWORD))
    }

    @Test
    fun GameTestState.`closing the checker with no space keeps its items and the session`() = checker { offer ->
        player.inv.set(0, InvObj(DAGGER))
        player.inv.set(1, InvObj(DAGGER))
        openChecker()
        player.ifButton(ServerCacheManager.fromComponent("component.ge_pricechecker:all"))
        advance()
        assertEquals(2, offer.count(DAGGER))

        for (slot in player.inv.indices) {
            player.inv.set(slot, InvObj(SWORD))
        }
        player.ui.closeModal = true
        advance()
        assertModalNotOpen(MAIN)
        assertFalse(player.forceDisconnect || player.pendingLogout || player.loggingOut)
        assertEquals(2, offer.count(DAGGER))
        assertEquals(28, player.inv.count(SWORD))

        player.inv.set(0, null)
        player.inv.set(1, null)
        openChecker()
        assertModalOpen(MAIN)
        assertTrue(offer.isEmpty())
        assertEquals(2, player.inv.count(DAGGER))
    }

    private fun GameTestState.checker(body: GameTestScope.(Inventory) -> Unit) =
        runGameTest(GuidePriceScript::class) {
            player.ifOpenOverlay("interface.wornitems", eventBus)
            body(player.invMap.getOrPut("inv.tradeoffer"))
        }

    private fun GameTestScope.openChecker() {
        player.ifButton(ServerCacheManager.fromComponent("component.wornitems:pricechecker"))
        advance()
    }

    private companion object {
        const val MAIN = "interface.ge_pricechecker"
        const val DAGGER = "obj.bronze_dagger"
        const val SWORD = "obj.bronze_sword"
    }
}

package org.rsmod.content.areas.city.karamja.npcs

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ShiloVillageCartsTest {
    @Test
    fun GameTestState.`pay-fare takes 200 coins once and only for a ride`() = runCartTest {
        val cart = placeMapLoc(CoordGrid(2777, 3211), "loc.brimhavencart")
        carryCoins(1970)
        player.opLoc3(cart)
        advance(2)
        assertEquals(1770, coins())
        assertEquals(BRIMHAVEN, player.coords)
        advance(2)
        assertEquals(SHILO_VILLAGE, player.coords)
        advance(10)
        assertEquals(1770, coins())

        player.teleport(BRIMHAVEN)
        carryCoins(199)
        advance(1)
        player.opLoc3(cart)
        advance(6)
        assertEquals(199, coins())
        assertEquals(BRIMHAVEN, player.coords)
    }

    @Test
    fun GameTestState.`boarding takes the quoted fare only after a yes`() = runCartTest {
        val cart = placeMapLoc(CoordGrid(2777, 3211), "loc.brimhavencart")
        for ((answer, left) in listOf(2 to 1970, 1 to 1872)) {
            player.teleport(BRIMHAVEN)
            carryCoins(1970)
            advance(1)
            player.opLoc2(cart)
            advance(3)
            resume("component.chat_left:continue")
            resume("component.chatmenu:options", answer)
            resume("component.chat_right:continue")
            advance(8)
            assertEquals(left, coins())
            assertEquals(if (answer == 1) SHILO_VILLAGE else BRIMHAVEN, player.coords)
            player.withProtectedAccess { ifClose() }
            advance(2)
        }
    }

    private fun GameTestState.runCartTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            PlayerItemStorage::class,
            PlayerItemStorageModule(),
            InvTransactionsScript::class,
            ShiloVillageCarts::class,
        ) {
            allocZoneCollision(BRIMHAVEN)
            allocZoneCollision(SHILO_VILLAGE)
            player.placeAt(BRIMHAVEN)
            advance(1)
            body()
        }

    private fun GameTestScope.carryCoins(count: Int) {
        player.clearInv()
        player.inv[0] = InvObj("obj.coins", count)
    }

    private fun GameTestScope.coins(): Int = player.inv.count("obj.coins")

    private fun GameTestScope.resume(component: String, option: Int = -1) {
        player.resumeActiveCoroutine(ResumePauseButtonInput(component, option))
        advance(1)
    }

    private companion object {
        val BRIMHAVEN = CoordGrid(2777, 3214)
        val SHILO_VILLAGE = CoordGrid(2834, 2951)
    }
}

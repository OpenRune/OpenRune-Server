package org.rsmod.content.areas.wilderness.locs

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.inv.storage.PlayerItemStorageModule
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ResourceAreaGateTest {
    @Test
    fun GameTestState.`the fee is taken only from a player who enters`() =
        runInjectedGameTest(
            PlayerItemStorage::class,
            PlayerItemStorageModule(),
            InvTransactionsScript::class,
            ResourceAreaGate::class,
        ) {
            allocZoneCollision(INSIDE)
            allocZoneCollision(OUTSIDE)
            val gate =
                placeMapLoc(
                    INSIDE,
                    "loc.wilderness_resource_gate",
                    LocShape.WallStraight,
                    LocAngle.North,
                )
            player.placeAt(OUTSIDE)
            fun answer(coins: Int, option: Int) {
                player.clearInv()
                player.inv[0] = InvObj("obj.coins", coins)
                player.opLoc1(gate)
                advance(2)
                player.resumeActiveCoroutine(
                    ResumePauseButtonInput("component.chatmenu:options", option)
                )
                advance(4)
            }

            answer(coins = 10_000, option = 2)
            assertEquals(10_000 to OUTSIDE, player.inv.count("obj.coins") to player.coords)

            answer(coins = 7_499, option = 1)
            assertEquals(7_499 to OUTSIDE, player.inv.count("obj.coins") to player.coords)

            answer(coins = 10_000, option = 1)
            assertEquals(2_500 to INSIDE, player.inv.count("obj.coins") to player.coords)

            player.opLoc1(gate)
            advance(4)
            assertEquals(2_500 to OUTSIDE, player.inv.count("obj.coins") to player.coords)
        }

    private companion object {
        val INSIDE = CoordGrid(3184, 3944)
        val OUTSIDE = CoordGrid(3184, 3945)
    }
}

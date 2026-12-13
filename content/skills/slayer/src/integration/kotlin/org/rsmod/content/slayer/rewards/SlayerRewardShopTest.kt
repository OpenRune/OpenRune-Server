package org.rsmod.content.slayer.rewards

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.slayer.SlayerInterfaces

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SlayerRewardShopTest {
    @Test
    fun GameTestState.`buy five refuses to deliver only one ring`() =
        runGameTest(SlayerRewardsScript::class) { assertBuyFiveRefused(freeSlots = 1) }

    @Test
    fun GameTestState.`buy five with a full inventory preserves points and items`() =
        runGameTest(SlayerRewardsScript::class) { assertBuyFiveRefused(freeSlots = 0) }

    @Test
    fun GameTestState.`buy five with enough room charges for and delivers five rings`() =
        runGameTest(SlayerRewardsScript::class) {
            preparePurchase(freeSlots = 5)
            buyFiveRings()

            assertEquals(0, SlayerRewardsPoints.getPoints(player))
            assertEquals(5, player.inv.count("obj.slayer_ring_8"))
            assertEquals(23, player.inv.count("obj.beer"))
        }

    private fun GameTestScope.assertBuyFiveRefused(freeSlots: Int) {
        preparePurchase(freeSlots)
        val before = player.inv.indices.map { player.inv[it] }
        buyFiveRings()

        assertEquals(375, SlayerRewardsPoints.getPoints(player))
        assertEquals(before, player.inv.indices.map { player.inv[it] })
        assertMessageSent("Not enough space in your inventory.")
    }

    private fun GameTestScope.preparePurchase(freeSlots: Int) {
        player.fillInv()
        for (slot in (player.inv.size - freeSlots) until player.inv.size) {
            player.inv[slot] = null
        }
        SlayerRewardsPoints.setPoints(player, 375)
        player.withProtectedAccess {
            SlayerInterfaces.openInterface(this, "npc.slayer_master_1_tureal")
        }
    }

    private fun GameTestScope.buyFiveRings() {
        val button = ServerCacheManager.fromComponent(SlayerRewardsScript.BUY_COMPONENT)
        player.ifButton(button, comsub = 0, op = IfButtonOp.Op3)
        advance()
    }
}

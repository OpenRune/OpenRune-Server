package org.rsmod.content.slayer.rewards

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.slayer.SlayerInterfaces
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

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

    @ParameterizedTest
    @CsvSource(
        "obj.slayer_herb_sack, inv.inv",
        "obj.slayer_herb_sack_open, inv.inv",
        "obj.slayer_herb_sack_silk, inv.inv",
        "obj.slayer_herb_sack_silk_open, inv.bank",
    )
    fun `owning a herb sack prevents another purchase`(
        sack: String,
        inventory: String,
        state: GameTestState,
    ) = state.runGameTest(SlayerRewardsScript::class) {
        prepareHerbSackPurchase()
        val owned = player.invMap.getOrPut(inventory)
        owned.set(0, InvObj(sack))
        val before = player.inv.indices.map { player.inv[it] }

        buyHerbSack()

        assertEquals(1500, SlayerRewardsPoints.getPoints(player))
        assertEquals(before, player.inv.indices.map { player.inv[it] })
        assertEquals(1, owned.count(sack))
        assertMessageSent("You can only own one herb sack at a time!")
    }

    @Test
    fun GameTestState.`first herb sack costs 750 points and delivers one sack`() =
        runGameTest(SlayerRewardsScript::class) {
            prepareHerbSackPurchase()

            buyHerbSack()

            assertEquals(750, SlayerRewardsPoints.getPoints(player))
            assertEquals(1, player.inv.count("obj.slayer_herb_sack"))
        }

    private fun GameTestScope.prepareHerbSackPurchase() {
        player.clearInv()
        player.setBaseLevel("stat.herblore", 58)
        SlayerRewardsPoints.setPoints(player, 1500)
        openRewards()
    }

    private fun GameTestScope.buyHerbSack() {
        val button = ServerCacheManager.fromComponent(SlayerRewardsScript.BUY_COMPONENT)
        player.ifButton(button, comsub = 3, op = IfButtonOp.Op2)
        advance()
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
            player.inv.set(slot, null)
        }
        SlayerRewardsPoints.setPoints(player, 375)
        openRewards()
    }

    private fun GameTestScope.openRewards() {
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

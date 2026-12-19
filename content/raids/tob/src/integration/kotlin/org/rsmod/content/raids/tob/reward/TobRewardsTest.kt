package org.rsmod.content.raids.tob.reward

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
class TobRewardsTest {
    private val loot = listOf(TobLootItem(COAL, 3000), TobLootItem(BODY, 1), TobLootItem(HELM, 1))

    @Test
    fun GameTestState.`claiming twice moves each item once`() =
        runInjectedGameTest(TobRewards::class) { rewards ->
            rewards.stock(player, loot)
            rewards.moveAll(player, player.inv, banking = false)
            rewards.moveAll(player, player.inv, banking = false)
            assertEquals(3000, player.inv.count(COAL))
            assertEquals(1, player.inv.count(BODY))
            assertEquals(1, player.inv.count(HELM))
            assertTrue(rewards.isEmpty(player))
        }

    @Test
    fun GameTestState.`a full backpack leaves the rest in the chest`() =
        runInjectedGameTest(TobRewards::class) { rewards ->
            for (slot in 0 until player.inv.size - 1) player.inv[slot] = InvObj(FILLER, 1)
            rewards.stock(player, loot)
            rewards.moveAll(player, player.inv, banking = false)
            assertEveryItemOnce(player, rewards, player.inv)
            assertTrue(!rewards.isEmpty(player))
        }

    @Test
    fun GameTestState.`banking into a nearly full bank moves what fits and keeps the rest`() =
        runInjectedGameTest(TobRewards::class) { rewards ->
            val bank = player.invMap.getOrPut(BANK)
            for (slot in 0 until bank.size - 1) bank[slot] = InvObj(FILLER, 1)
            rewards.stock(player, loot)
            rewards.moveAll(player, bank, banking = true)
            rewards.moveAll(player, bank, banking = true)
            assertEveryItemOnce(player, rewards, bank)
            assertEquals(1, bank.count { it == null || it.id != InvObj(FILLER, 1).id })
            assertTrue(!rewards.isEmpty(player))
        }

    private fun assertEveryItemOnce(player: Player, rewards: TobRewards, into: Inventory) {
        val left = rewards.rewards(player)
        assertEquals(3000, into.count(COAL) + into.count(UNNOTED_COAL) + left.count(COAL))
        assertEquals(1, into.count(BODY) + left.count(BODY))
        assertEquals(1, into.count(HELM) + left.count(HELM))
    }

    private companion object {
        const val COAL = "obj.cert_coal"
        const val UNNOTED_COAL = "obj.coal"
        const val BODY = "obj.rune_platebody"
        const val HELM = "obj.rune_full_helm"
        const val FILLER = "obj.bronze_dagger"
        const val BANK = "inv.bank"
    }
}

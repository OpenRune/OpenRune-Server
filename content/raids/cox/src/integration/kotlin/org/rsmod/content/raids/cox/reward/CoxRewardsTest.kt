package org.rsmod.content.raids.cox.reward

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.raids.cox.raid.CoxStorage.coxPrivateStore
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class CoxRewardsTest {
    private val loot =
        listOf(CoxLootItem(COAL, 3000), CoxLootItem(RELIC, 1), CoxLootItem(MAUL, 1))

    @Test
    fun GameTestState.`taking everything moves each item once`() =
        runInjectedGameTest(CoxRewards::class) { rewards ->
            rewards.stock(player, loot, unique = true)
            rewards.moveAll(player, player.inv, banking = false)
            rewards.moveAll(player, player.inv, banking = false)
            assertEquals(3000, player.inv.count(COAL))
            assertEquals(1, player.inv.count(RELIC))
            assertEquals(1, player.inv.count(MAUL))
            assertTrue(rewards.isEmpty(player))
        }

    @Test
    fun GameTestState.`a full backpack leaves the rest in the chest`() =
        runInjectedGameTest(CoxRewards::class) { rewards ->
            for (slot in 0 until player.inv.size - 1) player.inv[slot] = InvObj("obj.bronze_dagger", 1)
            rewards.stock(player, loot, unique = false)
            rewards.moveAll(player, player.inv, banking = false)
            val left = rewards.rewards(player)
            val total = { obj: String -> player.inv.count(obj) + left.count(obj) }
            assertEquals(3000, total(COAL))
            assertEquals(1, total(RELIC))
            assertEquals(1, total(MAUL))
            assertTrue(!rewards.isEmpty(player))
        }

    @Test
    fun GameTestState.`leaving puts unclaimed loot into private storage once`() =
        runInjectedGameTest(CoxRewards::class) { rewards ->
            rewards.stock(player, loot, unique = false)
            rewards.leave(player)
            rewards.leave(player)
            val store = player.coxPrivateStore
            assertEquals(3000, store.count(COAL))
            assertEquals(1, store.count(RELIC))
            assertEquals(1, store.count(MAUL))
            assertTrue(rewards.isEmpty(player))
        }

    @Test
    fun GameTestState.`a new raid's loot replaces the old pile`() =
        runInjectedGameTest(CoxRewards::class) { rewards ->
            rewards.stock(player, loot, unique = false)
            rewards.stock(player, listOf(CoxLootItem(RELIC, 1)), unique = false)
            assertEquals(0, rewards.rewards(player).count(COAL))
            assertEquals(1, rewards.rewards(player).count(RELIC))
        }

    private companion object {
        const val COAL = "obj.cert_coal"
        const val RELIC = "obj.raids_ancient_relic"
        const val MAUL = "obj.elder_maul"
    }
}

package org.rsmod.content.raids.cox.reward

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.bank.bankAdd
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.content.interfaces.bank.scripts.BankInvScript
import org.rsmod.content.raids.cox.raid.CoxStorage.coxPrivateStore
import org.rsmod.game.entity.Player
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

    @Test
    fun GameTestState.`banking into a full bank only stacks and leaves the rest in the chest`() =
        runInjectedGameTest(Banking::class) { banking ->
            val bank = player.invMap.getOrPut(BANK)
            player.bankCapacity = SMALL_CAPACITY
            bank[0] = InvObj(UNNOTED_COAL, 10)
            FILLER.forEachIndexed { i, obj -> bank[i + 1] = InvObj(obj, 1) }
            player.setVarBit(MAIN_TAB, SMALL_CAPACITY)
            banking.rewards.stock(player, loot, unique = false)

            banking.bankAll(this, player)

            val left = banking.rewards.rewards(player)
            assertEquals(3010, bank.count(UNNOTED_COAL))
            assertEquals(0, left.count(COAL))
            assertEquals(1, left.count(RELIC))
            assertEquals(1, left.count(MAUL))
            for (slot in SMALL_CAPACITY until bank.size) assertNull(bank[slot])
            assertEquals(SMALL_CAPACITY, player.vars[MAIN_TAB])
        }

    @Test
    fun GameTestState.`banking into a tabbed bank appends to the main tab and keeps unbankable items`() =
        runInjectedGameTest(Banking::class) { banking ->
            val bank = player.invMap.getOrPut(BANK)
            player.bankCapacity = SMALL_CAPACITY
            bank[0] = InvObj("obj.bronze_dagger", 1)
            bank[1] = InvObj("obj.iron_dagger", 1)
            bank[2] = InvObj("obj.steel_dagger", 1)
            player.setVarBit(TAB_ONE, 2)
            player.setVarBit(MAIN_TAB, 1)
            banking.rewards.stock(player, loot, unique = false)

            banking.bankAll(this, player)

            val left = banking.rewards.rewards(player)
            assertEquals(1, left.count(RELIC))
            assertEquals(0, left.count(COAL))
            assertEquals(0, left.count(MAUL))
            assertEquals(2, player.vars[TAB_ONE])
            assertEquals(3, player.vars[MAIN_TAB])
            assertEquals(3000, bank.count(UNNOTED_COAL))
            assertEquals(0, bank.count(RELIC))
            assertEquals(1, bank.count(MAUL))
            assertEquals(0, bank.count(COAL))
            assertEquals(3000, bank[3]?.count)

            val later = ServerCacheManager.getItem("obj.mithril_dagger".asRSCM(RSCMType.OBJ))!!
            assertEquals(1, player.bankAdd(later, 1))
            assertEquals(4, player.vars[MAIN_TAB])
        }

    @Test
    fun GameTestState.`the chest's bank-all fills the main tab and keeps the selected tab`() =
        runInjectedGameTest(CoxRewards::class, null, CoxRewardsScript::class) { rewards ->
            val bank = player.invMap.getOrPut(BANK)
            player.bankCapacity = SMALL_CAPACITY
            bank[0] = InvObj("obj.bronze_dagger", 1)
            player.setVarBit(TAB_ONE, 1)
            player.setVarBit(CURRENT_TAB, 1)
            val loot = listOf(CoxLootItem(COAL, 3000), CoxLootItem(MAUL, 1))
            rewards.stock(player, loot, unique = false)
            player.ifOpenMain(REWARD_INTERFACE)
            player.ifSetEvents(BANK_ALL, -1..-1, IfEvent.Op6)

            player.ifButton(ServerCacheManager.fromComponent(BANK_ALL), op = IfButtonOp.Op6)
            advance()

            assertTrue(rewards.isEmpty(player))
            assertEquals("obj.bronze_dagger".asRSCM(RSCMType.OBJ), bank[0]?.id)
            assertEquals(3000, bank.count(UNNOTED_COAL))
            assertEquals(1, bank.count(MAUL))
            assertEquals(1, player.vars[TAB_ONE])
            assertEquals(1, player.vars[CURRENT_TAB])
        }

    class Banking
    @Inject
    constructor(val rewards: CoxRewards, private val bankInv: BankInvScript) {
        fun bankAll(scope: GameTestScope, player: Player) {
            with(scope) {
                player.withProtectedAccess {
                    rewards.bankAll(player) { slot, count, from ->
                        with(bankInv) { invDeposit(slot, count, from) }
                    }
                }
                advance()
            }
        }
    }

    private companion object {
        const val COAL = "obj.cert_coal"
        const val RELIC = "obj.raids_ancient_relic"
        const val MAUL = "obj.elder_maul"
        const val UNNOTED_COAL = "obj.coal"
        const val BANK = "inv.bank"
        const val MAIN_TAB = "varbit.bank_tab_main"
        const val TAB_ONE = "varbit.bank_tab_1"
        const val CURRENT_TAB = "varbit.bank_currenttab"
        const val REWARD_INTERFACE = "interface.raids_rewards"
        const val BANK_ALL = "component.raids_rewards:bank"
        const val SMALL_CAPACITY = 8
        val FILLER =
            listOf(
                "obj.bronze_dagger",
                "obj.iron_dagger",
                "obj.steel_dagger",
                "obj.black_dagger",
                "obj.mithril_dagger",
                "obj.adamant_dagger",
                "obj.rune_dagger",
            )
    }
}

package org.rsmod.content.interfaces.bank.scripts

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class BankNeverStackTest {
    @Test
    fun GameTestState.`depositing bases one at a time grows the main tab per base`() =
        runBankTest {
            val bank = openBank(player)
            player.inv.set(0, InvObj(BASE))
            player.inv.set(1, InvObj(BASE))

            val side = ServerCacheManager.fromComponent("component.bankside:items")
            player.ifButton(side, comsub = 0, op = SIDE_INV_DEPOSIT_1)
            player.ifButton(side, comsub = 1, op = SIDE_INV_DEPOSIT_1)
            advance()

            assertEquals(listOf(InvObj(BASE), InvObj(BASE)), bank.toList().take(2))
            assertEquals(2, player.bankTabSizeMain)
            assertEquals(0, player.inv.occupiedSpace())

            val main = ServerCacheManager.fromComponent("component.bankmain:items")
            player.ifButton(main, comsub = 1, op = MAIN_INV_WITHDRAW_1)
            player.ifButton(main, comsub = 0, op = MAIN_INV_WITHDRAW_1)
            advance()

            assertEquals(2, player.inv.count { it == InvObj(BASE) })
            assertEquals(0, bank.occupiedSpace())
            assertEquals(0, player.bankTabSizeMain)
        }

    @Test
    fun GameTestState.`depositing bases one at a time into a tab keeps them inside it`() =
        runBankTest {
            val bank = openBank(player)
            bank.set(0, InvObj("obj.bronze_sword"))
            bank.set(1, InvObj("obj.bronze_dagger"))
            player.bankTabSize1 = 1
            player.bankTabSizeMain = 1
            player.selectedTab = BankTab.Tab1
            player.inv.set(0, InvObj(BASE))
            player.inv.set(1, InvObj(BASE))

            val side = ServerCacheManager.fromComponent("component.bankside:items")
            player.ifButton(side, comsub = 0, op = SIDE_INV_DEPOSIT_1)
            player.ifButton(side, comsub = 1, op = SIDE_INV_DEPOSIT_1)
            advance()

            assertEquals(
                listOf(InvObj("obj.bronze_sword"), InvObj(BASE), InvObj(BASE)),
                bank.toList().take(player.bankTabSize1),
            )
            assertEquals(InvObj("obj.bronze_dagger"), bank[3])
            assertEquals(1, player.bankTabSizeMain)
            assertEquals(4, bank.occupiedSpace())
        }

    @Test
    fun GameTestState.`depositing inventory into a tab makes room for every base`() =
        runBankTest {
            val bank = openBank(player)
            bank.set(0, InvObj("obj.bronze_sword"))
            bank.set(1, InvObj(BASE))
            bank.set(2, InvObj("obj.bronze_dagger"))
            player.bankTabSize1 = 2
            player.bankTabSizeMain = 1
            player.selectedTab = BankTab.Tab1
            player.inv.set(0, InvObj(BASE))
            player.inv.set(1, InvObj(BASE))

            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:depositinv"))
            advance()

            assertEquals(4, player.bankTabSize1)
            assertEquals(
                listOf(InvObj("obj.bronze_sword"), InvObj(BASE), InvObj(BASE), InvObj(BASE)),
                bank.toList().take(player.bankTabSize1),
            )
            assertEquals(InvObj("obj.bronze_dagger"), bank[4])
            assertEquals(1, player.bankTabSizeMain)
            assertEquals(0, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`withdraw 5 with room for one base moves one`() =
        runBankTest {
            val bank = openBank(player)
            repeat(3) { bank.set(it, InvObj(BASE))}
            player.bankTabSizeMain = 3
            for (slot in 1 until player.inv.size) {
                player.inv.set(slot, InvObj("obj.bronze_sword"))
            }

            val main = ServerCacheManager.fromComponent("component.bankmain:items")
            player.ifButton(main, comsub = 0, op = MAIN_INV_WITHDRAW_5)
            advance()

            assertEquals(InvObj(BASE), player.inv[0])
            assertEquals(2, bank.count { it == InvObj(BASE) })
            assertEquals(2, player.bankTabSizeMain)
        }

    @Test
    fun GameTestState.`withdraw 5 spanning tabs shrinks every emptied tab`() =
        runBankTest {
            val bank = openBank(player)
            repeat(3) { bank.set(it, InvObj(BASE))}
            player.bankTabSize1 = 1
            player.bankTabSize2 = 1
            player.bankTabSizeMain = 1
            player.selectedTab = BankTab.Tab1
            for (slot in 2 until player.inv.size) {
                player.inv.set(slot, InvObj("obj.bronze_sword"))
            }

            val main = ServerCacheManager.fromComponent("component.bankmain:items")
            player.ifButton(main, comsub = 0, op = MAIN_INV_WITHDRAW_5)
            advance()

            assertEquals(2, player.inv.count { it == InvObj(BASE) })
            assertEquals(1, bank.count { it == InvObj(BASE) })
            assertEquals(InvObj(BASE), bank[0])
            assertEquals(0, player.bankTabSize1)
            assertEquals(0, player.bankTabSize2)
            assertEquals(1, player.bankTabSizeMain)
            assertEquals(BankTab.Main, player.selectedTab)
        }

    @Test
    fun GameTestState.`emptying an earlier tab keeps the selection on the surviving tab`() =
        runBankTest {
            val bank = openBank(player)
            bank.set(0, InvObj(BASE))
            bank.set(1, InvObj(BASE))
            bank.set(2, InvObj("obj.bronze_sword"))
            bank.set(3, InvObj("obj.bronze_dagger"))
            player.bankTabSize1 = 1
            player.bankTabSize2 = 2
            player.bankTabSize3 = 1
            player.selectedTab = BankTab.Tab2

            val main = ServerCacheManager.fromComponent("component.bankmain:items")
            player.ifButton(main, comsub = 1, op = MAIN_INV_WITHDRAW_5)
            advance()

            assertEquals(2, player.inv.count { it == InvObj(BASE) })
            assertEquals(
                listOf(InvObj("obj.bronze_sword"), InvObj("obj.bronze_dagger")),
                bank.toList().take(2),
            )
            assertEquals(1, player.bankTabSize1)
            assertEquals(1, player.bankTabSize2)
            assertEquals(0, player.bankTabSize3)
            assertEquals(BankTab.Tab1, player.selectedTab)

            player.inv.set(2, InvObj("obj.lobster"))
            val side = ServerCacheManager.fromComponent("component.bankside:items")
            player.ifButton(side, comsub = 2, op = SIDE_INV_DEPOSIT_1)
            advance()

            assertEquals(
                listOf(InvObj("obj.bronze_sword"), InvObj("obj.lobster")),
                bank.toList().take(player.bankTabSize1),
            )
            assertEquals(InvObj("obj.bronze_dagger"), bank[2])
            assertEquals(1, player.bankTabSize2)
        }

    @Test
    fun GameTestState.`an old group beside a charged copy is withdrawn without losing any`() =
        runBankTest {
            val charged = InvObj(AMULET, vars = 7)
            val bank = openBank(player)
            bank.set(0, InvObj(AMULET, 6))
            bank.set(1, charged)
            player.bankTabSizeMain = 2
            for (slot in 2 until player.inv.size) {
                player.inv.set(slot, InvObj("obj.bronze_sword"))
            }

            val main = ServerCacheManager.fromComponent("component.bankmain:items")
            player.ifButton(main, comsub = 0, op = MAIN_INV_WITHDRAW_5)
            advance()

            assertEquals(2, player.inv.count { it == InvObj(AMULET) })
            assertEquals(listOf(InvObj(AMULET, 4), charged), bank.toList().take(2))

            for (slot in 2 until player.inv.size) {
                player.inv.set(slot, null)
            }
            player.ifButton(main, comsub = 0, op = MAIN_INV_WITHDRAW_5)
            advance()

            assertEquals(6, player.inv.count { it == InvObj(AMULET) })
            assertEquals(1, player.inv.count { it == charged })
            assertEquals(7, player.inv.occupiedSpace())
            assertEquals(0, bank.occupiedSpace())
            assertEquals(0, player.bankTabSizeMain)
        }

    private companion object {
        const val AMULET = "obj.cowbell_amulet"
        const val BASE = "obj.mm_potion_aaa_unfinished"
    }
}

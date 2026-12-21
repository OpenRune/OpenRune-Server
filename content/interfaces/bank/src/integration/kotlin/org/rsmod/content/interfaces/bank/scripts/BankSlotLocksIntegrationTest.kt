package org.rsmod.content.interfaces.bank.scripts

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.factory.itemType
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.placeholder
import org.rsmod.game.type.uncert

@Execution(ExecutionMode.SAME_THREAD)
@OptIn(UncheckedType::class)
class BankSlotLocksIntegrationTest {
    @Test
    fun GameTestState.`popup toggles and bankside op10 obey disabled state`() =
        runSlotLockTest {
            openBank(player)
            player.inv[0] = InvObj("obj.oak_logs", 1)

            // Disable locks via bankmain:locks Op2 -> neither 5422 nor 15915 can change while disabled.
            player.ifButton(com("component.bankmain:locks"), comsub = -1, op = IfButtonOp.Op2)
            advance()
            assertEquals(1, player.vars[VARBIT_IGNORE_LOCKS])

            // Open popup -> try toggling showop and slot 0 while disabled.
            player.ifButton(com("component.bankmain:locks"), comsub = -1, op = IfButtonOp.Op1)
            advance()
            assertTrue(player.ui.containsOverlay("interface.bank_side_locks"))

            player.ifButton(com("component.bank_side_locks:extraoptions"), comsub = -1, op = IfButtonOp.Op1)
            player.ifButton(com("component.bank_side_locks:slots"), comsub = 0, op = IfButtonOp.Op1)
            advance()
            assertEquals(0, player.vars[VARBIT_SHOW_OP])
            assertEquals(0, player.vars[VARBIT_LOCK_BITS])

            // Enable locks inside popup, enable right-click option, lock slot 0 and empty slot 5.
            player.ifButton(com("component.bank_side_locks:ignorelocks"), comsub = -1, op = IfButtonOp.Op1)
            player.ifButton(com("component.bank_side_locks:extraoptions"), comsub = -1, op = IfButtonOp.Op1)
            player.ifButton(com("component.bank_side_locks:slots"), comsub = 0, op = IfButtonOp.Op1)
            player.ifButton(com("component.bank_side_locks:slots"), comsub = 5, op = IfButtonOp.Op1)
            advance()
            assertEquals(0, player.vars[VARBIT_IGNORE_LOCKS])
            assertEquals(1, player.vars[VARBIT_SHOW_OP])
            assertEquals((1 shl 0) or (1 shl 5), player.vars[VARBIT_LOCK_BITS])

            // Done closes popup via count dialog resume 0.
            player.resumeCountDialog(0)
            advance()
            assertFalse(player.ui.containsOverlay("interface.bank_side_locks"))

            // bankside Op10 toggles lock when enabled + showop = 1 (including on empty slot 5).
            player.ifButton(com("component.bankside:items"), comsub = 5, op = IfButtonOp.Op10)
            advance()
            assertEquals(1 shl 0, player.vars[VARBIT_LOCK_BITS])
        }

    @Test
    fun GameTestState.`deposit inventory skips locked slots and conserves all items`() {
        for (tab in listOf(BankTab.Main, BankTab.Tab1)) {
            runSlotLockTest {
                val bank = openBank(player)
                setupTab(player, bank, tab)
                player.inv[0] = InvObj("obj.oak_logs", 1)
                player.inv[1] = InvObj("obj.willow_logs", 1)
                player.inv[2] = InvObj("obj.coins", 500)
                player.inv[3] = InvObj("obj.spade", 1)
                setLocks(player, slots = listOf(0, 2))
                val before = totals(player, bank)

                player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
                advance()

                assertEquals(before, totals(player, bank))
                assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
                assertNull(player.inv[1])
                assertEquals(InvObj("obj.coins", 500), player.inv[2])
                assertNull(player.inv[3])
                assertEquals(1, bank.count("obj.willow_logs"))
                assertEquals(1, bank.count("obj.spade"))
                assertEquals(0, bank.count("obj.oak_logs"))
                assertEquals(0, bank.count("obj.coins"))
            }
        }
    }

    @Test
    fun GameTestState.`deposit inventory with all held slots locked moves nothing`() {
        for (tab in listOf(BankTab.Main, BankTab.Tab1)) {
            runSlotLockTest {
                val bank = openBank(player)
                setupTab(player, bank, tab)
                player.inv[0] = InvObj("obj.oak_logs", 1)
                player.inv[1] = InvObj("obj.coins", 100)
                setLocks(player, slots = listOf(0, 1))
                val invBefore = player.inv.objs.toList()
                val bankBefore = bank.objs.toList()

                player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
                advance()

                assertEquals(invBefore, player.inv.objs.toList())
                assertEquals(bankBefore, bank.objs.toList())
            }
        }
    }

    @Test
    fun GameTestState.`deposit inventory keeps locked slots and no_bank items`() {
        for (tab in listOf(BankTab.Main, BankTab.Tab1)) {
            runSlotLockTest {
                val noBank =
                    ServerCacheManager.getItems().values.first {
                        it.param(params.no_bank) != 0 && !it.isPlaceholder && !it.isCert
                    }
                val bank = openBank(player)
                setupTab(player, bank, tab)
                player.inv[0] = InvObj("obj.oak_logs", 1)
                player.inv[1] = InvObj(noBank, 1)
                player.inv[2] = InvObj("obj.spade", 1)
                setLocks(player, slots = listOf(0))
                val before = totals(player, bank)

                player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
                advance()

                assertEquals(before, totals(player, bank))
                assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
                assertEquals(InvObj(noBank, 1), player.inv[1])
                assertNull(player.inv[2])
                assertEquals(1, bank.count("obj.spade"))
                assertEquals(0, bank.count("obj.oak_logs"))
            }
        }
    }

    @Test
    fun GameTestState.`locked item matching unlocked item or bank placeholder stays locked`() {
        for (tab in listOf(BankTab.Main, BankTab.Tab1)) {
            runSlotLockTest {
                val logs = itemType("obj.oak_logs")
                val logsPlaceholder = placeholder(logs)
                val bank = openBank(player)
                setupTab(player, bank, tab, extraBankItem = InvObj(logsPlaceholder, 1))
                player.inv[0] = InvObj("obj.oak_logs", 1)
                player.inv[1] = InvObj("obj.oak_logs", 1)
                player.inv[2] = InvObj("obj.cert_oak_logs", 5)
                setLocks(player, slots = listOf(0))
                val before = totals(player, bank)

                player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
                advance()

                assertEquals(before, totals(player, bank))
                assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
                assertNull(player.inv[1])
                assertNull(player.inv[2])
                assertEquals(6, bank.count("obj.oak_logs"))
            }
        }
    }

    @Test
    fun GameTestState.`full bank with locked and unlocked items loses or dupes nothing`() {
        for (tab in listOf(BankTab.Main, BankTab.Tab1)) {
            runSlotLockTest {
                val bank = openBank(player)
                player.bankCapacity = 2
                bank[0] = InvObj("obj.hammer", 1)
                bank[1] = InvObj("obj.chisel", 1)
                if (tab == BankTab.Tab1) {
                    player.bankTabSize1 = 1
                    player.bankTabSizeMain = 1
                } else {
                    player.bankTabSizeMain = 2
                }
                player.selectedTab = tab
                player.inv[0] = InvObj("obj.oak_logs", 1)
                player.inv[1] = InvObj("obj.spade", 1)
                player.inv[2] = InvObj("obj.hammer", 1)
                setLocks(player, slots = listOf(0))
                val before = totals(player, bank)

                player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
                advance()

                assertEquals(before, totals(player, bank))
                assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
                assertEquals(InvObj("obj.spade", 1), player.inv[1])
                assertNull(player.inv[2])
                assertEquals(2, bank.count("obj.hammer"))
            }
        }
    }

    @Test
    fun GameTestState.`bank stack at Int MAX_VALUE overflows nothing and keeps locked slots`() {
        for (tab in listOf(BankTab.Main, BankTab.Tab1)) {
            runSlotLockTest {
                val bank = openBank(player)
                setupTab(player, bank, tab, extraBankItem = InvObj("obj.coins", Int.MAX_VALUE))
                player.inv[0] = InvObj("obj.oak_logs", 1)
                player.inv[1] = InvObj("obj.coins", 500)
                player.inv[2] = InvObj("obj.spade", 1)
                setLocks(player, slots = listOf(0))
                val before = totals(player, bank)

                player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
                advance()

                assertEquals(before, totals(player, bank))
                assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
                assertEquals(InvObj("obj.coins", 500), player.inv[1])
                assertNull(player.inv[2])
                assertEquals(Int.MAX_VALUE, bank.count("obj.coins"))
                assertEquals(1, bank.count("obj.spade"))
            }
        }
    }

    @Test
    fun GameTestState.`locks disabled deposits slots even when lock bits are set`() =
        runSlotLockTest {
            val bank = openBank(player)
            player.inv[0] = InvObj("obj.oak_logs", 1)
            player.inv[1] = InvObj("obj.spade", 1)
            setLocks(player, slots = listOf(0, 1), disabled = true)
            val before = totals(player, bank)

            player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
            advance()

            assertEquals(before, totals(player, bank))
            assertTrue(player.inv.isEmpty())
            assertEquals(1, bank.count("obj.oak_logs"))
            assertEquals(1, bank.count("obj.spade"))
        }

    @Test
    fun GameTestState.`double clicking deposit inventory in one tick deposits unlocked items once`() =
        runSlotLockTest {
            val bank = openBank(player)
            player.inv[0] = InvObj("obj.oak_logs", 1)
            player.inv[1] = InvObj("obj.spade", 1)
            setLocks(player, slots = listOf(0))
            val before = totals(player, bank)

            player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
            player.ifButton(com("component.bankmain:depositinv"), comsub = -1, op = IfButtonOp.Op1)
            advance()

            assertEquals(before, totals(player, bank))
            assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
            assertNull(player.inv[1])
            assertEquals(1, bank.count("obj.spade"))
        }

    @Test
    fun GameTestState.`deposit worn ignores inventory slot lock bits`() =
        runSlotLockTest {
            val bank = openBank(player)
            player.worn[0] = InvObj("obj.bronze_med_helm", 1)
            player.inv[0] = InvObj("obj.oak_logs", 1)
            setLocks(player, slots = (0 until 28).toList())
            val before = totals(player, bank)

            player.ifButton(com("component.bankmain:depositworn"), comsub = -1, op = IfButtonOp.Op1)
            advance()

            assertEquals(before, totals(player, bank))
            assertNull(player.worn[0])
            assertEquals(1, bank.count("obj.bronze_med_helm"))
            assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
        }

    @Test
    fun GameTestState.`bankside wornops op9 refuses locked slots`() =
        runSlotLockTest {
            val bank = openBank(player)
            player.inv[0] = InvObj("obj.coins", 500)
            player.inv[1] = InvObj("obj.oak_logs", 1)
            setLocks(player, slots = listOf(0, 1))
            val before = totals(player, bank)

            player.ifButton(com("component.bankside:wornops"), comsub = 0, op = IfButtonOp.Op9)
            player.ifButton(com("component.bankside:wornops"), comsub = 1, op = IfButtonOp.Op9)
            advance()

            assertEquals(before, totals(player, bank))
            assertEquals(InvObj("obj.coins", 500), player.inv[0])
            assertEquals(InvObj("obj.oak_logs", 1), player.inv[1])
            assertEquals(0, bank.count("obj.coins"))
            assertEquals(0, bank.count("obj.oak_logs"))
        }

    @Test
    fun GameTestState.`deposit all into tab1 with locked copies deposits only unlocked copies`() =
        runSlotLockTest {
            val bank = openBank(player)
            setupTab(player, bank, BankTab.Tab1)
            player.inv[0] = InvObj("obj.oak_logs", 1)
            player.inv[1] = InvObj("obj.oak_logs", 1)
            player.inv[2] = InvObj("obj.oak_logs", 1)
            setLocks(player, slots = listOf(0))
            val before = totals(player, bank)

            player.ifButton(com("component.bankside:items"), comsub = 1, op = SIDE_INV_DEPOSIT_ALL)
            advance()

            assertEquals(before, totals(player, bank))
            assertEquals(InvObj("obj.oak_logs", 1), player.inv[0])
            assertNull(player.inv[1])
            assertNull(player.inv[2])
            assertEquals(2, bank.count("obj.oak_logs"))
            assertEquals(2, player.bankTabSize1)
            assertEquals(1, player.bankTabSizeMain)
        }

    private fun GameTestState.runSlotLockTest(testBody: GameTestScope.() -> Unit) {
        runInjectedGameTest(
            AttackStyles::class,
            object : AbstractModule() {
                override fun configure() {
                    bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
                }
            },
            BankInvScript::class,
            BankOpenScript::class,
            BankSlotLockScript::class,
            WeaponAttackStylesScript::class,
        ) { testBody() }
    }

    private fun setupTab(
        player: Player,
        bank: Inventory,
        tab: BankTab,
        extraBankItem: InvObj? = null,
    ) {
        if (tab == BankTab.Tab1) {
            bank[0] = InvObj("obj.hammer", 1)
            if (extraBankItem != null) {
                bank[1] = extraBankItem
                bank[2] = InvObj("obj.chisel", 1)
                player.bankTabSize1 = 2
            } else {
                bank[1] = InvObj("obj.chisel", 1)
                player.bankTabSize1 = 1
            }
            player.bankTabSizeMain = 1
        } else {
            bank[0] = InvObj("obj.chisel", 1)
            if (extraBankItem != null) {
                bank[1] = extraBankItem
                player.bankTabSizeMain = 2
            } else {
                player.bankTabSizeMain = 1
            }
        }
        player.selectedTab = tab
    }

    private fun setLocks(player: Player, slots: List<Int>, disabled: Boolean = false) {
        val mask = slots.fold(0) { acc, slot -> acc or (1 shl slot) }
        VarPlayerIntMapSetter.set(player, VARBIT_IGNORE_LOCKS, if (disabled) 1 else 0)
        VarPlayerIntMapSetter.set(player, VARBIT_LOCK_BITS, mask)
    }

    private fun totals(player: Player, bank: Inventory): Map<Int, Long> {
        val counts = HashMap<Int, Long>()
        for (inv in listOf(player.inv, player.worn, bank)) {
            for (obj in inv.objs) {
                if (obj == null) continue
                val type = ServerCacheManager.getItem(obj.id) ?: continue
                if (type.isPlaceholder) continue
                val base = uncert(type).id
                counts[base] = (counts[base] ?: 0L) + obj.count.toLong()
            }
        }
        return counts
    }

    private fun com(name: String) = ServerCacheManager.fromComponent(name)

    private companion object {
        private const val VARBIT_IGNORE_LOCKS = "varbit.bank_side_slot_ignoreinvlocks"
        private const val VARBIT_SHOW_OP = "varbit.bank_side_slot_showop"
        private const val VARBIT_LOCK_BITS = "varbit.bank_side_slot_overview"
    }
}

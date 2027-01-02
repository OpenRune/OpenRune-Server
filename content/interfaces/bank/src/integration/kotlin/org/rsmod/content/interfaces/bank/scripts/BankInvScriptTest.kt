package org.rsmod.content.interfaces.bank.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.interfaces.IfSetEventsV2
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.game.outgoing.misc.player.TriggerOnDialogAbort
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.config.refs.params
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.factory.itemType
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.getOrNull
import org.rsmod.game.type.placeholder
import org.rsmod.api.invtx.set

/* Obj transaction system is not thread-safe. */
/*
 * It is important to note that the bank inv type automatically uncertifies banknotes, so you may
 * run into unexpected bank inv results after certain transactions if you are not aware of the
 * objs being used as input.
 */
@Execution(ExecutionMode.SAME_THREAD)
@OptIn(UncheckedType::class)
class BankInvScriptTest {
    @Test
    fun GameTestState.`withdraw single obj`() =
        runBankTest {
            val bank = openBank(player)
            bank.set(0, InvObj(1, 1))
            bank.set(1, InvObj(2, 1))
            bank.set(3, InvObj(3, 5))
            bank.set(4, InvObj(4, 1))
            player.bankTabSizeMain = 5

            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:items"), comsub = 3, op = MAIN_INV_WITHDRAW_1)
            advance()

            assertEquals(InvObj(3, 1), player.inv[0])
            assertEquals(InvObj(3, 4), bank[3])

            // Withdrawing from first slot.
            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:items"), comsub = 0, op = MAIN_INV_WITHDRAW_1)
            advance()

            // Rest of objs should shift to occupy the empty slot.
            assertEquals(InvObj(1, 1), player.inv[1])
            assertEquals(InvObj(2, 1), bank[0])
            assertNull(bank[1])
            assertEquals(InvObj(3, 4), bank[2])
            assertEquals(InvObj(4, 1), bank[3])
        }

    @Test
    fun GameTestState.`withdraw obj with MAX_VALUE count`() =
        runBankTest {
            val stackable = itemType("obj.coins")

            val nonStackable = ServerCacheManager.getItems().values.firstOrNull { !it.isStackable }
            checkNotNull(nonStackable) {
                "Could not find an ItemServerType without `isStackable` flag."
            }

            val bank = openBank(player)
            bank.set(0, InvObj(1, 1))
            bank.set(1, InvObj(2, 1))
            bank.set(3, InvObj(nonStackable, 100))
            bank.set(4, InvObj(stackable, 100))
            player.bankTabSizeMain = 5

            // Withdraw stackable obj.
            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:items"), comsub = 4, op = MAIN_INV_WITHDRAW_X)
            advance()

            player.resumeCountDialog(Int.MAX_VALUE)
            advance()

            assertEquals(InvObj(stackable, 100), player.inv[0])
            assertNull(bank[4])

            // Withdraw non-stackable obj.
            val expectedWithdraw = player.inv.freeSpace()
            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:items"), comsub = 3, op = MAIN_INV_WITHDRAW_X)
            advance()

            player.resumeCountDialog(Int.MAX_VALUE)
            advance()

            assertEquals(expectedWithdraw, player.inv.count(nonStackable))
            assertTrue(player.inv.isFull())
            assertEquals(InvObj(nonStackable, 100 - expectedWithdraw), bank[3])

            assertEquals(InvObj(stackable, 100), player.inv[0])
            assertNull(bank[4])
        }

    @Test
    fun GameTestState.`withdraw un-certifiable obj as cert`() =
        runBankTest {
            val noCert = firstObjType { it.certlink == 0 }
            val bank = openBank(player)
            bank.set(0, InvObj(noCert, 100))
            player.bankTabSizeMain = 1
            player.withdrawCert = true

            player.clearInv()
            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:items"), comsub = 0, op = MAIN_INV_WITHDRAW_5)
            advance()

            assertEquals(InvObj(noCert, 1), player.inv[0])
            assertEquals(InvObj(noCert, 1), player.inv[1])
            assertEquals(InvObj(noCert, 1), player.inv[2])
            assertEquals(InvObj(noCert, 1), player.inv[3])
            assertEquals(InvObj(noCert, 1), player.inv[4])
            assertEquals(InvObj(noCert, 95), bank[0])
        }

    @Test
    fun GameTestState.`withdraw over non-stackable capacity`() =
        runBankTest {
            val noStack = firstObjType { !it.isStackable }
            val bank = openBank(player)
            bank.set(0, InvObj(noStack, 100))
            player.bankTabSizeMain = 1

            player.clearInv()
            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:items"), comsub = 0, op = MAIN_INV_WITHDRAW_ALL)
            advance()

            val expectedInv = player.inv.indices.map { InvObj(noStack, 1) }
            assertEquals(expectedInv, player.inv.toList())
            assertEquals(InvObj(noStack, 100 - 28), bank[0])
        }

    @Test
    fun GameTestState.`withdraw over stackable capacity`() =
        runBankTest {
            val stackable = firstObjType { it.isStackable }
            val bank = openBank(player)
            bank.set(0, InvObj(stackable, Int.MAX_VALUE))
            player.bankTabSizeMain = 1

            player.clearInv()
            player.inv.set(0, InvObj(stackable, 1000))

            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:items"), comsub = 0, op = MAIN_INV_WITHDRAW_ALL)
            advance()

            assertEquals(InvObj(stackable, Int.MAX_VALUE), player.inv[0])
            assertEquals(InvObj(stackable, 1000), bank[0])
        }

    @Test
    fun GameTestState.`configure a rune pouch without moving items`() =
        runBankTest {
            val bank = openBank(player)
            bank.set(0, InvObj("obj.airrune", 10))
            player.bankTabSizeMain = 1
            val pouch = InvObj("obj.bh_rune_pouch")
            player.inv.set(3, pouch)
            val bankBefore = bank.toList()
            val invBefore = player.inv.toList()
            val component = ServerCacheManager.fromComponent("component.bankside:items")

            player.ifButton(component, comsub = 3, op = IfButtonOp.Op1, obj = pouch.id)
            advance()

            assertModalOpen("interface.bankmain")
            assertEquals(bankBefore, bank.toList())
            assertEquals(invBefore, player.inv.toList())

            player.ifClose()
            advance()
            player.ifButton(component, comsub = 3, op = IfButtonOp.Op1, obj = pouch.id)
            advance()

            assertModalNotOpen("interface.bankmain")
            assertEquals(bankBefore, bank.toList())
            assertEquals(invBefore, player.inv.toList())
        }

    @Test
    fun GameTestState.`configure a rune pouch during a pending deposit`() =
        runBankTest {
            val bank = openBank(player)
            val coins = InvObj("obj.coins", 10)
            val pouch = InvObj("obj.bh_rune_pouch")
            player.inv.set(0, coins)
            player.inv.set(1, pouch)
            val component = ServerCacheManager.fromComponent("component.bankside:items")

            player.ifButton(component, comsub = 0, op = SIDE_INV_DEPOSIT_X, obj = coins.id)
            advance()

            player.ifButton(component, comsub = 1, op = IfButtonOp.Op1, obj = pouch.id)
            advance()
            assertTrue(client.contains(TriggerOnDialogAbort))

            player.resumeCountDialog(5)
            advance()

            assertModalOpen("interface.bankmain")
            assertEquals(coins, player.inv[0])
            assertEquals(pouch, player.inv[1])
            assertTrue(bank.isEmpty())
        }

    @Test
    fun GameTestState.`examine op leaves the bank alone`() =
        runBankTest {
            val lobster = itemType("obj.lobster")
            val bank = openBank(player)
            bank.set(0, InvObj(lobster, 10))
            player.bankTabSizeMain = 1
            player.clearInv()
            advance()

            player.ifButton(
                ServerCacheManager.fromComponent("component.bankmain:items"),
                comsub = 0,
                op = MAIN_INV_EXAMINE,
            )
            advance()

            val examined =
                client.filterIsInstance<RunClientScript>().filter { it.id == EXAMINE_SCRIPT }
            assertEquals(1, examined.size)
            assertEquals(InvObj(lobster, 10), bank[0])
            assertTrue(player.inv.isEmpty())
        }

    @Test
    fun GameTestState.`placeholder op withdraws the stack and keeps its slot`() =
        runBankTest {
            val lobster = itemType("obj.lobster")
            val bank = openBank(player)
            bank.set(0, InvObj("obj.coins", 500))
            bank.set(1, InvObj(lobster, 3))
            bank.set(2, InvObj("obj.spade", 1))
            player.bankTabSizeMain = 3
            player.clearInv()

            player.ifButton(
                ServerCacheManager.fromComponent("component.bankmain:items"),
                comsub = 1,
                op = MAIN_INV_PLACEHOLDER,
            )
            advance()

            assertEquals(3, player.inv.count(lobster))
            assertEquals(InvObj("obj.coins", 500), bank[0])
            assertEquals(placeholder(lobster).id, bank[1]?.id)
            assertEquals(InvObj("obj.spade", 1), bank[2])
            assertEquals(3, player.bankTabSizeMain)
        }

    @ParameterizedTest
    @CsvSource("false, true", "true, true", "false, false", "true, false")
    fun `bulk clearing preserves bank tab boundaries`(
        clearFillers: Boolean,
        keepMainItem: Boolean,
        state: GameTestState,
    ) =
        state.runBankTest {
            fun marker(item: String): InvObj =
                if (clearFillers) InvObj("obj.bank_filler", vars = 1)
                else InvObj(placeholder(itemType(item)), 1)

            val bank = openBank(player)
            val tabItem = InvObj("obj.hammer", 2)
            val mainItem = InvObj("obj.chisel", 3)
            bank.set(0, marker("obj.oak_logs"))
            bank.set(1, tabItem)
            bank.set(2, marker("obj.lobster"))
            bank.set(3, if (keepMainItem) mainItem else marker("obj.willow_logs"))
            player.bankTabSize1 = 1
            player.bankTabSize2 = 2
            player.bankTabSizeMain = 1

            if (clearFillers) {
                player.ifButton(
                    ServerCacheManager.fromComponent("component.bankmain:items"),
                    comsub = 0,
                    op = IfButtonOp.Op8,
                )
            } else {
                player.ifButton(ServerCacheManager.fromComponent("component.bankmain:release_placeholders"))
            }
            advance()
            player.resumeCountDialog(1)
            advance()

            assertEquals(1, player.bankTabSize1)
            assertEquals(0, player.bankTabSize2)
            assertEquals(tabItem, bank[0])

            val mainStart = BankTab.tabs.sumOf { it.occupiedSpace(player) }
            assertEquals(1, mainStart)
            assertEquals(if (keepMainItem) 1 else 0, player.bankTabSizeMain)
            assertEquals(if (keepMainItem) mainItem else null, bank[mainStart])
            assertEquals(if (keepMainItem) 2 else 1, bank.occupiedSpace())
        }

    @Test
    fun GameTestState.`bank fillers extend main only after filling a gap`() =
        runBankTest {
            val bank = openBank(player)
            val first = InvObj("obj.coins", 500)
            val last = InvObj("obj.spade", 1)
            val filler = InvObj("obj.bank_filler", vars = 1)
            bank.set(0, first)
            bank.set(1, InvObj("obj.lobster", 1))
            bank.set(2, last)
            player.bankTabSizeMain = 3

            player.ifButton(
                ServerCacheManager.fromComponent("component.bankmain:items"),
                comsub = 1,
                op = MAIN_INV_WITHDRAW_1,
            )
            advance()
            assertNull(bank[1])

            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:bank_filler_1"))
            advance()
            val confirm = ServerCacheManager.fromComponent("component.bankmain:bank_filler_confirm")
            player.ifButton(confirm)
            advance()

            assertEquals(3, player.bankTabSizeMain)
            assertEquals(first, bank[0])
            assertEquals(filler, bank[1])
            assertEquals(last, bank[2])
            assertNull(bank[3])

            player.ifButton(confirm)
            advance()

            assertEquals(4, player.bankTabSizeMain)
            assertEquals(first, bank[0])
            assertEquals(filler, bank[1])
            assertEquals(last, bank[2])
            assertEquals(filler, bank[3])
        }

    @Test
    fun GameTestState.`bank items enable configure charges, placeholder and examine ops`() =
        runBankTest {
            val items = ServerCacheManager.fromComponent("component.bankmain:items")
            openBank(player)

            val message =
                client.filterIsInstance<IfSetEventsV2>().single {
                    it.interfaceId == items.interfaceId &&
                        it.componentId == items.component &&
                        it.start == 0
                }
            val events =
                (message.events2.toLong() shl 32) or (message.events1.toLong() and 0xFFFFFFFFL)
            for (op in listOf(IfEvent.Op9, IfEvent.Op10, IfEvent.Op11)) {
                assertTrue(events and op.bitmask != 0L)
            }
        }

    @Test
    fun GameTestState.`configure charges op does not withdraw anything`() =
        runBankTest {
            val blowpipe = itemType("obj.toxic_blowpipe_loaded")
            val bank = openBank(player)
            bank.set(0, InvObj(blowpipe, 1))
            player.bankTabSizeMain = 1
            player.clearInv()

            player.ifButton(
                ServerCacheManager.fromComponent("component.bankmain:items"),
                comsub = 0,
                op = MAIN_INV_CONFIGURE_CHARGES,
            )
            advance()

            assertEquals(InvObj(blowpipe, 1), bank[0])
            assertTrue(player.inv.isEmpty())
        }

    @Test
    fun GameTestState.`deposit single obj`() =
        runBankTest {
            val bank = openBank(player)
            player.inv.set(0, InvObj(1, 1))
            player.inv.set(3, InvObj(2, 100))
            player.inv.set(4, InvObj(3, 1))
            player.inv.set(10, InvObj(4, 1))
            player.inv.set(27, InvObj(5, 1))

            check(bank.isEmpty())

            player.ifButton(ServerCacheManager.fromComponent("component.bankside:items"), comsub = 3, op = SIDE_INV_DEPOSIT_1)
            advance()

            assertEquals(InvObj(2, 1), bank[0])
            assertEquals(InvObj(2, 99), player.inv[3])
            assertEquals(1, bank.occupiedSpace())
            assertEquals(5, player.inv.occupiedSpace())
        }

    @ParameterizedTest
    @ValueSource(ints = [0, 2])
    fun `deposit notes into another tab preserves tab boundaries`(stackSlot: Int, state: GameTestState) =
        state.runBankTest {
            val bank = openBank(player)
            val contents = mutableListOf(InvObj("obj.bronze_dagger"), InvObj("obj.bronze_sword"), InvObj("obj.airrune", 7))
            contents[stackSlot] = InvObj("obj.lobster", 10)
            contents.forEachIndexed { slot, obj -> bank.set(slot, obj)}
            player.bankTabSize1 = 1
            player.bankTabSize2 = 1
            player.bankTabSize3 = 1
            player.selectedTab = BankTab.Tab2
            player.inv.set(0, InvObj("obj.cert_lobster", 5))
            val tabSizes = BankTab.entries.map { it.occupiedSpace(player) }

            val component = ServerCacheManager.fromComponent("component.bankside:items")
            player.ifButton(component, comsub = 0, op = SIDE_INV_DEPOSIT_ALL)
            advance()

            contents[stackSlot] = InvObj("obj.lobster", 15)
            assertNull(player.inv[0])
            assertEquals(tabSizes, BankTab.entries.map { it.occupiedSpace(player) })
            assertEquals(contents, bank.toList().take(contents.size))
            assertEquals(contents.size, bank.occupiedSpace())
        }

    @Test
    fun GameTestState.`deposit obj with MAX_VALUE count`() =
        runBankTest {
            val bank = openBank(player)
            player.inv.set(0, InvObj(1, 1))
            player.inv.set(3, InvObj(2, 100))
            player.inv.set(4, InvObj(3, 1))
            player.inv.set(10, InvObj(4, 1))
            player.inv.set(27, InvObj(5, 1))

            check(bank.isEmpty())

            player.ifButton(ServerCacheManager.fromComponent("component.bankside:items"), comsub = 3, op = SIDE_INV_DEPOSIT_X)
            advance()

            player.resumeCountDialog(Int.MAX_VALUE)
            advance()

            assertNull(player.inv[3])
            assertEquals(InvObj(2, 100), bank[0])
            assertEquals(1, bank.occupiedSpace())
            assertEquals(4, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`deposit full inv`() =
        runBankTest {
            val bank = openBank(player)
            player.inv.set(0, InvObj(1, 1))
            player.inv.set(3, InvObj(2, 100))
            player.inv.set(4, InvObj(3, 1))
            player.inv.set(10, InvObj(4, 1))
            player.inv.set(27, InvObj(5, 1))

            check(bank.isEmpty())

            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:depositinv"))
            advance()

            assertEquals(5, bank.occupiedSpace())
            assertEquals(0, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`deposit full worn`() =
        runBankTest {
            val bank = openBank(player)
            player.worn.set(3, InvObj(1, 1))
            player.worn.set(12, InvObj(2, 100))
            player.worn.set(1, InvObj(3, 1))

            check(bank.isEmpty())

            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:depositworn"))
            advance()

            assertEquals(3, bank.occupiedSpace())
            assertEquals(0, player.worn.occupiedSpace())
        }

    @Test
    fun GameTestState.`deposit single unbankable obj`() =
        runBankTest {
            val unbankable = ServerCacheManager.getItems().values.firstOrNull { it.param(params.no_bank) != 0 }
            checkNotNull(unbankable) { "Could not find an ItemServerType with `no_bank` param." }

            val bank = openBank(player)
            player.inv.set(3, InvObj(unbankable, 1))

            check(bank.isEmpty())

            player.ifButton(ServerCacheManager.fromComponent("component.bankside:items"), comsub = 3, op = SIDE_INV_DEPOSIT_1)
            advance()

            assertEquals(InvObj(unbankable, 1), player.inv[3])
            assertEquals(0, bank.occupiedSpace())
            assertEquals(1, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`deposit full inv with unbankable obj`() =
        runBankTest {
            val unbankable = ServerCacheManager.getItems().values.firstOrNull { it.param(params.no_bank) != 0 }
            checkNotNull(unbankable) { "Could not find an ItemServerType with `no_bank` param." }

            val bank = openBank(player)
            player.inv.set(0, InvObj(1, 1))
            player.inv.set(3, InvObj(unbankable, 1))
            player.inv.set(4, InvObj(3, 1))
            player.inv.set(10, InvObj(4, 1))
            player.inv.set(27, InvObj(5, 1))

            check(bank.isEmpty())

            player.ifButton(ServerCacheManager.fromComponent("component.bankmain:depositinv"))
            advance()

            assertEquals(4, bank.occupiedSpace())
            assertEquals(1, player.inv.occupiedSpace())
            assertEquals(InvObj(unbankable, 1), player.inv[3])
        }

    @Test
    fun GameTestState.`deposit into focused tab`() =
        runBankTest {
            val bank = openBank(player)
            player.inv.set(0, InvObj(1, 1))
            player.inv.set(3, InvObj(2, 100))
            player.inv.set(4, InvObj(3, 1))
            player.inv.set(10, InvObj(4, 1))
            player.inv.set(27, InvObj(5, 1))

            check(bank.isEmpty())

            player.selectedTab = BankTab.Tab1
            player.ifButton(ServerCacheManager.fromComponent("component.bankside:items"), comsub = 3, op = SIDE_INV_DEPOSIT_1)

            advance()
            assertEquals(InvObj(2, 99), player.inv[3])
            assertEquals(InvObj(2, 1), bank[0])
            assertEquals(1, bank.occupiedSpace())
            assertEquals(5, player.inv.occupiedSpace())
            assertEquals(1, BankTab.Tab1.occupiedSpace(player))

            player.selectedTab = BankTab.Main
            player.ifButton(ServerCacheManager.fromComponent("component.bankside:items"), comsub = 0, op = SIDE_INV_DEPOSIT_1)

            advance()
            assertNull(player.inv[0])
            assertEquals(InvObj(1, 1), bank[1])
            assertEquals(2, bank.occupiedSpace())
            assertEquals(4, player.inv.occupiedSpace())
            assertEquals(1, BankTab.Main.occupiedSpace(player))
            assertEquals(1, BankTab.Tab1.occupiedSpace(player))

            player.ifButton(ServerCacheManager.fromComponent("component.bankside:items"), comsub = 3, op = SIDE_INV_DEPOSIT_5)

            advance()
            assertEquals(InvObj(2, 94), player.inv[3])
            assertEquals(InvObj(2, 6), bank[0])
            assertEquals(2, bank.occupiedSpace())
            assertEquals(4, player.inv.occupiedSpace())
            assertEquals(1, BankTab.Tab1.occupiedSpace(player))

            player.selectedTab = BankTab.Tab1
            player.ifButton(ServerCacheManager.fromComponent("component.bankside:items"), comsub = 4, op = SIDE_INV_DEPOSIT_1)

            advance()
            assertNull(player.inv[4])
            assertEquals(InvObj(2, 6), bank[0]) // Initial obj deposited in tab 1
            assertEquals(InvObj(3, 1), bank[1]) // Obj deposited in main tab
            assertEquals(InvObj(1, 1), bank[2]) // New obj deposited in tab 1
            assertEquals(3, bank.occupiedSpace())
            assertEquals(3, player.inv.occupiedSpace())
            assertEquals(2, BankTab.Tab1.occupiedSpace(player))
            assertEquals(1, BankTab.Main.occupiedSpace(player))
        }

    @Test
    fun GameTestState.`drag side inv`() =
        runBankTest {
            openBank(player)

            player.inv.set(0, InvObj(1, 1))
            player.inv.set(3, InvObj(2, 5))
            player.inv.set(6, InvObj(3, 1))

            player.ifButtonD(ServerCacheManager.fromComponent("component.bankside:items"), fromComsub = 0, intoComsub = 3)

            advance()
            assertEquals(InvObj(2, 5), player.inv[0])
            assertEquals(InvObj(1, 1), player.inv[3])
            assertEquals(InvObj(3, 1), player.inv[6])
            assertEquals(3, player.inv.occupiedSpace())

            player.ifButtonD(ServerCacheManager.fromComponent("component.bankside:items"), fromComsub = 3, intoComsub = 10)

            advance()
            assertEquals(InvObj(2, 5), player.inv[0])
            assertEquals(InvObj(1, 1), player.inv[10])
            assertEquals(InvObj(3, 1), player.inv[6])
            assertNull(player.inv[3])
            assertEquals(3, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`drag main inv`() =
        runBankTest {
            val bank = openBank(player)
            check(bank.isEmpty())

            val tab1 =
                listOf(
                    InvObj(1, 1),
                    InvObj(2, 1),
                    InvObj(3, 1),
                    null,
                    InvObj(4, 1),
                    null,
                    InvObj(5, 1),
                )

            val tab2 = listOf(InvObj(6, 1), InvObj(7, 1), InvObj(8, 1), InvObj(9, 1), InvObj(10, 1))

            val tab3 = listOf(InvObj(11, 1), null, null, null, InvObj(12, 1), null, InvObj(13, 1))

            val combined = (tab1 + tab2 + tab3).toTypedArray()
            combined.forEachIndexed { slot, obj -> bank.set(slot, obj) }
            player.bankTabSize1 = tab1.size
            player.bankTabSize2 = tab2.size
            player.bankTabSize3 = tab3.size

            // Insert from slot 7 to slot 11 in tab 2.
            player.insertMode = true
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:items"), fromComsub = 7, intoComsub = 11)

            advance()
            assertEquals(InvObj(7, 1), bank[7])
            assertEquals(InvObj(8, 1), bank[8])
            assertEquals(InvObj(9, 1), bank[9])
            assertEquals(InvObj(10, 1), bank[10])
            assertEquals(InvObj(6, 1), bank[11])
            assertEquals(tab2.size, player.bankTabSize2)

            // Insert from slot 16 to slot 18 in tab 3.
            player.insertMode = true
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:items"), fromComsub = 16, intoComsub = 18)

            advance()
            assertEquals(InvObj(11, 1), bank[12])
            assertNull(bank[13])
            assertNull(bank[14])
            assertNull(bank[15])
            assertNull(bank[16])
            assertEquals(InvObj(13, 1), bank[17])
            assertEquals(InvObj(12, 1), bank[18])
            assertEquals(tab3.size, player.bankTabSize3)

            // Swap slot 0 obj with occupied slot 2.
            player.insertMode = false
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:items"), fromComsub = 0, intoComsub = 2)

            advance()
            assertEquals(InvObj(3, 1), bank[0])
            assertEquals(InvObj(1, 1), bank[2])

            // Swap slot 0 with empty slot 3. This should cause all items to shift to the left.
            player.insertMode = false
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:items"), fromComsub = 0, intoComsub = 3)

            advance()
            assertEquals(InvObj(2, 1), bank[0])
            assertEquals(InvObj(1, 1), bank[1])
            assertEquals(InvObj(3, 1), bank[2])
            assertEquals(InvObj(4, 1), bank[3])
            assertNull(bank[4])
            assertEquals(InvObj(5, 1), bank[5])
            assertEquals(tab1.size - 1, player.bankTabSize1)
        }

    @Test
    fun GameTestState.`drag between tab invs`() =
        runBankTest {
            val bank = openBank(player)
            check(bank.isEmpty())

            val tab1 =
                listOf(
                    InvObj(1, 1),
                    InvObj(2, 1),
                    InvObj(3, 1),
                    null,
                    InvObj(4, 1),
                    null,
                    InvObj(5, 1),
                )

            val tab2 = listOf(InvObj(6, 1), InvObj(7, 1), InvObj(8, 1), InvObj(9, 1), InvObj(10, 1))

            val tab3 = listOf(InvObj(11, 1), null, null, null, InvObj(12, 1), null, InvObj(13, 1))

            val combined = (tab1 + tab2 + tab3).toTypedArray()
            combined.forEachIndexed { slot, obj -> bank.set(slot, obj) }
            player.bankTabSize1 = tab1.size
            player.bankTabSize2 = tab2.size
            player.bankTabSize3 = tab3.size

            player.insertMode = false
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:items"), fromComsub = 9, intoComsub = 0)

            advance()
            assertEquals(InvObj(8, 1), bank[0])
            assertEquals(InvObj(2, 1), bank[1])
            assertEquals(InvObj(3, 1), bank[2])
            assertNull(bank[3])
            assertEquals(InvObj(4, 1), bank[4])
            assertNull(bank[5])
            assertEquals(InvObj(5, 1), bank[6])
            assertEquals(InvObj(6, 1), bank[7])
            assertEquals(InvObj(7, 1), bank[8])
            assertEquals(InvObj(1, 1), bank[9])
            assertEquals(tab1.size, player.bankTabSize1)
            assertEquals(tab2.size, player.bankTabSize2)

            // Swap back to initial state.
            player.insertMode = false
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:items"), fromComsub = 9, intoComsub = 0)

            advance()
            assertEquals(InvObj(1, 1), bank[0])
            assertEquals(InvObj(2, 1), bank[1])
            assertEquals(InvObj(3, 1), bank[2])
            assertNull(bank[3])
            assertEquals(InvObj(4, 1), bank[4])
            assertNull(bank[5])
            assertEquals(InvObj(5, 1), bank[6])
            assertEquals(InvObj(6, 1), bank[7])
            assertEquals(InvObj(7, 1), bank[8])
            assertEquals(InvObj(8, 1), bank[9])
            assertEquals(tab1.size, player.bankTabSize1)
            assertEquals(tab2.size, player.bankTabSize2)

            // Insert from tab 2 into tab 1.
            player.insertMode = true
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:items"), fromComsub = 9, intoComsub = 0)

            advance()
            assertEquals(InvObj(8, 1), bank[0])
            assertEquals(InvObj(1, 1), bank[1])
            assertEquals(InvObj(2, 1), bank[2])
            assertEquals(InvObj(3, 1), bank[3])
            assertNull(bank[4])
            assertEquals(InvObj(4, 1), bank[5])
            assertNull(bank[6])
            assertEquals(InvObj(5, 1), bank[7])
            assertEquals(InvObj(6, 1), bank[8])
            assertEquals(InvObj(7, 1), bank[9])
            assertEquals(InvObj(9, 1), bank[10])
            assertEquals(tab1.size + 1, player.bankTabSize1)
            assertEquals(tab2.size - 1, player.bankTabSize2)
        }

    @Test
    fun GameTestState.`drag from tab inv to tab upper component`() =
        runBankTest {
            val bank = openBank(player)
            check(bank.isEmpty())

            val tab1 =
                listOf(
                    InvObj(1, 1),
                    InvObj(2, 1),
                    InvObj(3, 1),
                    null,
                    InvObj(4, 1),
                    null,
                    InvObj(5, 1),
                )

            val tab2 = listOf(InvObj(6, 1), InvObj(7, 1), InvObj(8, 1), InvObj(9, 1), InvObj(10, 1))

            val tab3 = listOf(InvObj(11, 1), null, null, null, InvObj(12, 1), null, InvObj(13, 1))

            val combined = (tab1 + tab2 + tab3).toTypedArray()
            combined.forEachIndexed { slot, obj -> bank.set(slot, obj) }
            player.bankTabSize1 = tab1.size
            player.bankTabSize2 = tab2.size
            player.bankTabSize3 = tab3.size

            val tab1Comsub = bank_comsubs.other_tabs.first

            // Even with swap mode enabled, dragging into a new tab acts as a shift/insert.
            player.insertMode = false
            player.ifButtonD(
                fromComponent = ServerCacheManager.fromComponent("component.bankmain:items"),
                fromComsub = 9,
                fromObj = getOrNull(bank[9]),
                intoComponent = ServerCacheManager.fromComponent("component.bankmain:tabs"),
                intoComsub = tab1Comsub + 2,
                intoObj = null,
            )

            advance()
            assertEquals(InvObj(9, 1), bank[9])
            assertEquals(InvObj(10, 1), bank[10])
            assertEquals(InvObj(11, 1), bank[11])
            assertEquals(InvObj(8, 1), bank[12])
            assertNull(bank[13])
            assertNull(bank[14])
            assertEquals(InvObj(12, 1), bank[15])
            assertNull(bank[16])
            assertEquals(InvObj(13, 1), bank[17])
            assertEquals(tab2.size - 1, player.bankTabSize2)
            // Obj inserted into tab took a previously empty slot - size does not increase.
            assertEquals(tab3.size, player.bankTabSize3)
        }

    @Test
    fun GameTestState.`drag bank tabs`() =
        runBankTest {
            val bank = openBank(player)
            check(bank.isEmpty())

            val tab1 =
                listOf(
                    InvObj(1, 1),
                    InvObj(2, 1),
                    InvObj(3, 1),
                    null,
                    InvObj(4, 1),
                    null,
                    InvObj(5, 1),
                )

            val tab2 = listOf(InvObj(6, 1), InvObj(7, 1), InvObj(8, 1), InvObj(9, 1), InvObj(10, 1))

            val tab3 = listOf(InvObj(11, 1), null, null, null, InvObj(12, 1), null, InvObj(13, 1))

            val combined = (tab1 + tab2 + tab3).toTypedArray()
            combined.forEachIndexed { slot, obj -> bank.set(slot, obj) }
            player.bankTabSize1 = tab1.size
            player.bankTabSize2 = tab2.size
            player.bankTabSize3 = tab3.size

            val tab1Comsub = bank_comsubs.other_tabs.first
            val initialSize = bank.occupiedSpace()

            fun assertTabSizes(tabSize1: Int, tabSize2: Int, tabSize3: Int) {
                assertEquals(player.bankTabSize1, tabSize1)
                assertEquals(player.bankTabSize2, tabSize2)
                assertEquals(player.bankTabSize3, tabSize3)
                assertEquals(initialSize, bank.occupiedSpace())
            }

            // Shift from 1st tab index to 3rd tab index.
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:tabs"), tab1Comsub, tab1Comsub + 2)

            advance()
            assertEquals(tab2, bank.objs.copyOfRange(0, tab2.size).toList())
            assertEquals(tab3, bank.objs.copyOfRange(tab2.size, tab2.size + tab3.size).toList())
            assertEquals(tab1, bank.objs.copyOfRange(tab2.size + tab3.size, combined.size).toList())
            assertTabSizes(tab2.size, tab3.size, tab1.size)

            // Shift from 1st tab index to 3rd tab index.
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:tabs"), tab1Comsub, tab1Comsub + 2)

            advance()
            assertEquals(tab3, bank.objs.copyOfRange(0, tab3.size).toList())
            assertEquals(tab1, bank.objs.copyOfRange(tab3.size, tab3.size + tab1.size).toList())
            assertEquals(tab2, bank.objs.copyOfRange(tab3.size + tab1.size, combined.size).toList())
            assertTabSizes(tab3.size, tab1.size, tab2.size)

            // Shift from 2nd tab index to 1st tab index.
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:tabs"), tab1Comsub + 1, tab1Comsub)

            advance()
            assertEquals(tab1, bank.objs.copyOfRange(0, tab1.size).toList())
            assertEquals(tab3, bank.objs.copyOfRange(tab1.size, tab1.size + tab3.size).toList())
            assertEquals(tab2, bank.objs.copyOfRange(tab1.size + tab3.size, combined.size).toList())
            assertTabSizes(tab1.size, tab3.size, tab2.size)

            // Shift from 2nd tab index to 3rd tab index.
            player.ifButtonD(ServerCacheManager.fromComponent("component.bankmain:tabs"), tab1Comsub + 1, tab1Comsub + 2)

            advance()
            assertEquals(tab1, bank.objs.copyOfRange(0, tab1.size).toList())
            assertEquals(tab2, bank.objs.copyOfRange(tab1.size, tab1.size + tab2.size).toList())
            assertEquals(tab3, bank.objs.copyOfRange(tab1.size + tab2.size, combined.size).toList())
            assertTabSizes(tab1.size, tab2.size, tab3.size)
        }

    /*
     * It is important for bank to compress on if_close as there are certain mechanics that can
     * deposit objs into banks without the player opening it. If it did not compress on close, these
     * objs would take up "empty" slots instead of new slots. (We know this is how it is handled in
     * the official game)
     */
    @Test
    fun GameTestState.`compress bank on close`() =
        runBankTest {
            val bank = openBank(player)
            check(bank.isEmpty())

            bank.set(0, InvObj(1, 1))
            bank.set(1, null)
            bank.set(2, InvObj(3, 1))
            bank.set(3, null)
            bank.set(4, InvObj(5, 1))
            bank.set(5, InvObj(6, 1))
            bank.set(6, null)
            bank.set(7, InvObj(8, 1))
            bank.set(8, null)
            bank.set(9, null)
            bank.set(10, InvObj(11, 1))

            player.bankTabSize1 = 5
            player.bankTabSize2 = 5
            player.bankTabSizeMain = 1

            player.ifClose()

            advance()
            assertEquals(6, bank.lastOccupiedSlot())
            assertEquals(InvObj(1, 1), bank[0])
            assertEquals(InvObj(3, 1), bank[1])
            assertEquals(InvObj(5, 1), bank[2])
            assertEquals(InvObj(6, 1), bank[3])
            assertEquals(InvObj(8, 1), bank[4])
            assertEquals(InvObj(11, 1), bank[5])
            assertEquals(3, player.bankTabSize1)
            assertEquals(2, player.bankTabSize2)
            assertEquals(1, player.bankTabSizeMain)
        }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `banking a fresh ensouled head stacks it as the tradeable head`(
        all: Boolean,
        state: GameTestState,
    ) =
        state.runBankTest {
            val bank = openBank(player)
            bank.set(0, InvObj("obj.coins", 10))
            bank.set(1, InvObj("obj.arceuus_corpse_bear", 4))
            player.bankTabSizeMain = 2
            player.inv.set(0, InvObj("obj.arceuus_corpse_bear_initial"))
            player.inv.set(1, InvObj("obj.arceuus_corpse_bear"))

            if (all) {
                player.ifButton(ServerCacheManager.fromComponent("component.bankmain:depositinv"))
            } else {
                val component = ServerCacheManager.fromComponent("component.bankside:items")
                player.ifButton(component, comsub = 0, op = SIDE_INV_DEPOSIT_1)
                player.ifButton(component, comsub = 1, op = SIDE_INV_DEPOSIT_1)
            }
            advance(2)

            assertTrue(player.inv.isEmpty())
            assertEquals(InvObj("obj.coins", 10), bank[0])
            assertEquals(InvObj("obj.arceuus_corpse_bear", 6), bank[1])
            assertEquals(2, bank.occupiedSpace())
        }

    private companion object {
        private const val EXAMINE_SCRIPT = 6003
    }
}

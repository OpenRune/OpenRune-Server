package org.rsmod.content.interfaces.bank.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class BankSlotLockDepositTest {
    @Test
    fun GameTestState.`locked non-stackable without unlocked copies is refused`() = runBankTest {
        val bank = openBank(player)
        player.clearInv()
        player.inv.set(3, InvObj("obj.oak_logs"))
        lock(3)

        for (op in listOf(SIDE_INV_DEPOSIT_1, SIDE_INV_DEPOSIT_5, SIDE_INV_DEPOSIT_ALL)) {
            deposit(3, op)
            assertEquals(1, messageCount(INVENTORY_LOCKED))
        }

        assertEquals(InvObj("obj.oak_logs"), player.inv[3])
        assertTrue(bank.isEmpty())
    }

    @Test
    fun GameTestState.`locked stackable and noted slots are refused`() = runBankTest {
        val bank = openBank(player)
        player.clearInv()
        player.inv.set(0, InvObj("obj.coins", 500))
        player.inv.set(1, InvObj("obj.cert_oak_logs", 20))
        lock(0, 1)

        deposit(0, SIDE_INV_DEPOSIT_ALL)
        assertEquals(1, messageCount(SLOT_LOCKED))
        deposit(1, SIDE_INV_DEPOSIT_1)
        assertEquals(1, messageCount(SLOT_LOCKED))

        assertEquals(InvObj("obj.coins", 500), player.inv[0])
        assertEquals(InvObj("obj.cert_oak_logs", 20), player.inv[1])
        assertTrue(bank.isEmpty())
    }

    @Test
    fun GameTestState.`deposit all from an unlocked slot leaves locked copies`() = runBankTest {
        val bank = openBank(player)
        player.clearInv()
        for (slot in 0..5) {
            player.inv.set(slot, InvObj("obj.oak_logs"))
        }
        lock(0, 4)

        deposit(2, SIDE_INV_DEPOSIT_ALL)

        assertEquals(setOf(0, 4), player.inv.indices.filter { player.inv[it] != null }.toSet())
        assertEquals(4, bank.count("obj.oak_logs"))
    }

    @Test
    fun GameTestState.`clicking a locked copy deposits only unlocked copies`() = runBankTest {
        val bank = openBank(player)
        player.clearInv()
        for (slot in 0..2) {
            player.inv.set(slot, InvObj("obj.oak_logs"))
        }
        lock(0)

        deposit(0, SIDE_INV_DEPOSIT_1)
        assertEquals(1, bank.count("obj.oak_logs"))
        deposit(0, SIDE_INV_DEPOSIT_5)

        assertEquals(InvObj("obj.oak_logs"), player.inv[0])
        assertEquals(1, player.inv.occupiedSpace())
        assertEquals(2, bank.count("obj.oak_logs"))
    }

    @Test
    fun GameTestState.`failed deposit keeps locked and unlocked copies`() = runBankTest {
        val bank = openBank(player)
        bank.set(0, InvObj("obj.oak_logs", Int.MAX_VALUE))
        player.bankTabSizeMain = 1
        player.clearInv()
        player.inv.set(0, InvObj("obj.oak_logs"))
        player.inv.set(1, InvObj("obj.oak_logs"))
        lock(0)

        deposit(1, SIDE_INV_DEPOSIT_ALL)

        assertEquals(2, player.inv.count("obj.oak_logs"))
        assertEquals(InvObj("obj.oak_logs", Int.MAX_VALUE), bank[0])
    }

    @Test
    fun GameTestState.`disabled locks do not block deposits`() = runBankTest {
        val bank = openBank(player)
        player.clearInv()
        player.inv.set(0, InvObj("obj.coins", 500))
        lock(0)
        VarPlayerIntMapSetter.set(player, "varbit.bank_side_slot_ignoreinvlocks", 1)

        deposit(0, SIDE_INV_DEPOSIT_ALL)

        assertNull(player.inv[0])
        assertEquals(500, bank.count("obj.coins"))
    }

    @Test
    fun GameTestState.`deposit inventory explains when only locked items are held`() = runBankTest {
        val bank = openBank(player)
        val depositInv = ServerCacheManager.fromComponent("component.bankmain:depositinv")
        player.clearInv()
        lock(0)

        player.ifButton(depositInv)
        advance()
        assertEquals(1, messageCount("You have nothing to deposit."))

        player.inv.set(0, InvObj("obj.oak_logs"))
        player.ifButton(depositInv)
        advance()
        assertEquals(1, messageCount("Items in locked slots are not deposited"))
        assertEquals(InvObj("obj.oak_logs"), player.inv[0])
        assertTrue(bank.isEmpty())
    }

    private fun GameTestScope.lock(vararg slots: Int) {
        val bits = slots.fold(0) { acc, slot -> acc or (1 shl slot) }
        VarPlayerIntMapSetter.set(player, "varbit.bank_side_slot_overview", bits)
    }

    private fun GameTestScope.deposit(slot: Int, op: IfButtonOp) {
        val items = ServerCacheManager.fromComponent("component.bankside:items")
        player.ifButton(items, comsub = slot, op = op)
        advance()
    }

    private fun GameTestScope.messageCount(text: String): Int =
        client.filterIsInstance<MessageGame>().count { it.message == text }

    private companion object {
        private const val SLOT_LOCKED =
            "You have locked this slot. View the bank's Lock settings to unlock it."
        private const val INVENTORY_LOCKED =
            "The inventory has locked slots. View the bank's Lock settings to unlock slots."
    }
}

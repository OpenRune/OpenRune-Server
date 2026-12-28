package org.rsmod.content.travel.balloons

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.table.BalloonLogRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.travel.balloons.BalloonLogs.depositLogs
import org.rsmod.content.travel.balloons.BalloonLogs.payFare
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class BalloonLogsTest {
    @Test
    fun GameTestState.`a fare takes exactly its logs from the pack and nothing without them`() =
        runGameTest(BalloonScript::class) {
            reset()
            repeat(12) { player.inv[it] = InvObj(OAK) }
            assertEquals(true, pay(cost = 10))
            assertEquals(2, player.inv.count { it?.id == oak().obj.id })
            assertEquals(false, pay(cost = 10))
            assertEquals(2, player.inv.count { it?.id == oak().obj.id })
            assertEquals(0, player.vars[STORED])
        }

    @Test
    fun GameTestState.`a fare uses the crate when the pack is empty or storage comes first`() =
        runGameTest(BalloonScript::class) {
            reset()
            player.setVarBit(STORED, 4)
            assertEquals(true, pay(cost = 1))
            assertEquals(3, player.vars[STORED])
            player.inv[0] = InvObj(OAK, 1)
            player.setVarBit(BalloonLogs.STORAGE_FIRST, 1)
            assertEquals(true, pay(cost = 1))
            assertEquals(2, player.vars[STORED])
            assertEquals(InvObj(OAK, 1), player.inv[0])
        }

    @Test
    fun GameTestState.`storing moves unnoted logs first and stops at the crate limit`() =
        runGameTest(BalloonScript::class) {
            reset()
            player.fillInv()
            player.inv[0] = InvObj(OAK, 1)
            player.inv[1] = InvObj(OAK, 1)
            player.inv[2] = InvObj(NOTED_OAK, 20)
            player.setVarBit(STORED, 90)
            assertEquals(10, deposit(Int.MAX_VALUE))
            assertEquals(100, player.vars[STORED])
            assertEquals(null, player.inv[0])
            assertEquals(null, player.inv[1])
            assertEquals(InvObj(NOTED_OAK, 12), player.inv[2])
            assertEquals(0, deposit(5))
            assertEquals(InvObj(NOTED_OAK, 12), player.inv[2])
        }

    @Test
    fun GameTestState.`storing never counts logs that are no longer held`() =
        runGameTest(BalloonScript::class) {
            reset()
            player.inv[4] = InvObj(NOTED_OAK, 3)
            assertEquals(3, deposit(50))
            assertEquals(3, player.vars[STORED])
            assertEquals(null, player.inv[4])
            assertEquals(0, deposit(50))
            assertEquals(3, player.vars[STORED])
        }

    private fun GameTestScope.reset() {
        player.clearInv()
        player.setVarBit(STORED, 0)
        player.setVarBit(BalloonLogs.STORAGE_FIRST, 0)
    }

    private fun GameTestScope.pay(cost: Int): Boolean {
        var paid = false
        player.withProtectedAccess { paid = payFare(oak(), cost) }
        advance()
        return paid
    }

    private fun GameTestScope.deposit(requested: Int): Int {
        var moved = 0
        player.withProtectedAccess { moved = depositLogs(oak(), requested) }
        advance()
        return moved
    }

    private fun oak(): BalloonLogRow = BalloonLogRow.getRow("dbrow.balloon_log_oak")

    private companion object {
        const val OAK = "obj.oak_logs"
        const val NOTED_OAK = "obj.cert_oak_logs"
        const val STORED = "varbit.balloon_stored_oak_logs"
    }
}

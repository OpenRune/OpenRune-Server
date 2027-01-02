package org.rsmod.content.skills.construction.servants

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Isolated
class ServantTripTest {
    @Test
    fun `handover into a full backpack leaves the remainder with the servant`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val held = player.inventory(HELD, size = HELD_SIZE)
        for (slot in 0 until BACKPACK_SIZE) backpack.set(slot, InvObj(FILLER))
        for (slot in 0 until 5) held.set(slot, InvObj(PLANK))

        val before = backpack.count(PLANK) + held.count(PLANK)
        handover(player, held, backpack)

        assertEquals(before, backpack.count(PLANK) + held.count(PLANK), "nothing may be destroyed")
        assertEquals(5, held.count(PLANK), "a full backpack keeps the goods with the servant")
        assertEquals(BACKPACK_SIZE, backpack.count(FILLER), "the backpack must be untouched")
    }

    @Test
    fun `handover into a part-full backpack moves what fits and keeps the rest`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val held = player.inventory(HELD, size = HELD_SIZE)
        for (slot in 0 until BACKPACK_SIZE - 2) backpack.set(slot, InvObj(FILLER))
        for (slot in 0 until 5) held.set(slot, InvObj(PLANK))

        val before = backpack.count(PLANK) + held.count(PLANK)
        handover(player, held, backpack)

        assertEquals(before, backpack.count(PLANK) + held.count(PLANK), "nothing may be destroyed")
        assertEquals(2, backpack.count(PLANK), "only the free slots are filled")
        assertEquals(3, held.count(PLANK), "the remainder stays with the servant")
    }

    @Test
    fun `a sawmill trip is paid for and loaded together`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val held = player.inventory(HELD, size = HELD_SIZE)
        backpack.set(0, InvObj(COINS, 500))
        for (slot in 1..5) backpack.set(slot, InvObj(LOGS))

        assertTrue(loadServant(player, backpack, held, SAWMILL_COST, FIVE_PLANKS))

        assertEquals(0, backpack.count(COINS))
        assertEquals(0, backpack.count(LOGS))
        assertEquals(5, held.count(PLANK))
    }

    @Test
    fun `a trip that cannot be paid for or carried changes nothing`() {
        val player = Player()
        for ((coins, logs, freeHeld) in listOf(Triple(499, 5, 26), Triple(500, 4, 26), Triple(500, 5, 4))) {
            val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
            val held = player.inventory(HELD, size = HELD_SIZE)
            backpack.set(0, InvObj(COINS, coins))
            for (slot in 1..logs) backpack.set(slot, InvObj(LOGS))
            for (slot in 0 until HELD_SIZE - freeHeld) held.set(slot, InvObj(FILLER))

            assertFalse(loadServant(player, backpack, held, SAWMILL_COST, FIVE_PLANKS))

            assertEquals(coins, backpack.count(COINS))
            assertEquals(logs, backpack.count(LOGS))
            assertEquals(0, held.count(PLANK))
            assertEquals(HELD_SIZE - freeHeld, held.count(FILLER))
        }
    }

    @Test
    fun `depositing into a full bank keeps what does not fit`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val bank = player.inventory("inv.bank", size = 2)
        bank.set(0, InvObj(PLANK, 10))
        bank.set(1, InvObj(FILLER, 1))
        backpack.set(0, InvObj(PLANK))
        backpack.set(1, InvObj(LOGS))

        assertFalse(depositSlots(player, backpack, bank, listOf(0, 1)))

        assertEquals(11, bank.count(PLANK))
        assertEquals(1, backpack.count(LOGS))
        assertEquals(0, backpack.count(PLANK))
    }

    @Test
    fun `an unpaid servant still wants paying after a relog`() {
        val player = Player()
        val held = player.inventory(HELD, size = HELD_SIZE)

        assertEquals(ServantState.Phase.AwaitingPayment, restoredPhase(held, tripsUntilPay = 0))
        assertEquals(ServantState.Phase.Idle, restoredPhase(held, tripsUntilPay = 1))
        held.set(0, InvObj(PLANK))
        assertEquals(ServantState.Phase.AwaitingPickup, restoredPhase(held, tripsUntilPay = 0))
    }

    private fun handover(player: Player, held: Inventory, backpack: Inventory) {
        handBackHeldItems(player, held, backpack, overflow = null)
    }

    private fun Player.inventory(name: String, size: Int): Inventory =
        Inventory(name, size).also { it.owner = this }

    private companion object {
        const val BACKPACK_SIZE = 28
        const val HELD_SIZE = 26
        const val HELD = "inv.poh_servant_inv"
        const val PLANK = "obj.woodplank"
        const val FILLER = "obj.beer"
        const val COINS = "obj.coins"
        const val LOGS = "obj.logs"

        val SAWMILL_COST
            get() = listOf(
                ObjCount(COINS.asRSCM(RSCMType.OBJ), 500),
                ObjCount(LOGS.asRSCM(RSCMType.OBJ), 5),
            )
        val FIVE_PLANKS
            get() = ObjCount(PLANK.asRSCM(RSCMType.OBJ), 5)

        @JvmStatic
        @BeforeAll
        fun installTransactions() {
            ServerCacheManager.init(240).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}

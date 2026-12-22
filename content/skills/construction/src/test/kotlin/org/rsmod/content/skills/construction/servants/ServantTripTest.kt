package org.rsmod.content.skills.construction.servants

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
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

/**
 * A trip in progress keeps its goods in `inv.poh_servant_inv`, so handing them back is a move
 * between two inventories and a destination with no room must not destroy the remainder. Both
 * cases run the production handover.
 */
@Isolated
class ServantTripTest {
    @Test
    fun `handover into a full backpack leaves the remainder with the servant`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val held = player.inventory(HELD, size = HELD_SIZE)
        for (slot in 0 until BACKPACK_SIZE) backpack[slot] = InvObj(FILLER)
        for (slot in 0 until 5) held[slot] = InvObj(PLANK)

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
        for (slot in 0 until BACKPACK_SIZE - 2) backpack[slot] = InvObj(FILLER)
        for (slot in 0 until 5) held[slot] = InvObj(PLANK)

        val before = backpack.count(PLANK) + held.count(PLANK)
        handover(player, held, backpack)

        assertEquals(before, backpack.count(PLANK) + held.count(PLANK), "nothing may be destroyed")
        assertEquals(2, backpack.count(PLANK), "only the free slots are filled")
        assertEquals(3, held.count(PLANK), "the remainder stays with the servant")
    }

    /** Runs the production handover, with no bank to overflow into. */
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

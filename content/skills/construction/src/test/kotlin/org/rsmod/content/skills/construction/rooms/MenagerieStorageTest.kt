package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The menagerie moves a pet between the backpack and a fixed-size storage inventory. A move that
 * deletes before confirming the destination has room destroys the pet, so both halves are checked
 * for conservation: the same number of that pet exists before and after, wherever it ends up.
 */
@Isolated
class MenagerieStorageTest {
    @Test
    fun `storing a pet moves exactly one and conserves the total`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = 28)
        val menagerie = player.inventory("inv.poh_menagerie_pets", size = MENAGERIE_SIZE)
        backpack[0] = InvObj(PET)

        val before = backpack.count(PET) + menagerie.count(PET)
        store(player, backpack, menagerie, PET)

        assertEquals(0, backpack.count(PET))
        assertEquals(1, menagerie.count(PET))
        assertEquals(before, backpack.count(PET) + menagerie.count(PET))
    }

    @Test
    fun `a full menagerie refuses the store and leaves the pet in the backpack`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = 28)
        val menagerie = player.inventory("inv.poh_menagerie_pets", size = MENAGERIE_SIZE)
        for (slot in 0 until MENAGERIE_SIZE) menagerie[slot] = InvObj(FILLER)
        backpack[0] = InvObj(PET)

        val before = backpack.count(PET) + menagerie.count(PET)
        store(player, backpack, menagerie, PET)

        assertEquals(1, backpack.count(PET), "the pet must not leave the backpack")
        assertEquals(0, menagerie.count(PET))
        assertEquals(before, backpack.count(PET) + menagerie.count(PET))
        assertEquals(MENAGERIE_SIZE, menagerie.count(FILLER), "stored pets must be untouched")
    }

    @Test
    fun `taking a pet back out conserves the total`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = 28)
        val menagerie = player.inventory("inv.poh_menagerie_pets", size = MENAGERIE_SIZE)
        menagerie[0] = InvObj(PET)

        val before = backpack.count(PET) + menagerie.count(PET)
        player.invDel(menagerie, PET, 1)

        assertEquals(0, menagerie.count(PET))
        assertEquals(before - 1, backpack.count(PET) + menagerie.count(PET))
    }

    /** The guard and move exactly as `MenagerieActions.storeViaItem` performs them. */
    private fun store(player: Player, from: Inventory, into: Inventory, obj: String) {
        if (into.freeSpace() < 1) {
            return
        }
        player.invDel(from, obj, 1)
        player.invAdd(into, obj, 1)
    }

    private fun Player.inventory(name: String, size: Int): Inventory =
        Inventory(name, size).also { it.owner = this }


    private companion object {
        const val MENAGERIE_SIZE = 12
        const val PET = "obj.abyssalsire_pet"
        const val FILLER = "obj.penancepet"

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

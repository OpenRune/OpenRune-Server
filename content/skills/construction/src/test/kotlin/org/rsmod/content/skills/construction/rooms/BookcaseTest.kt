package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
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
class BookcaseTest {
    private val player = Player()
    private val inv = Inventory("inv.inv", 28).also { it.owner = player }

    @Test
    fun `only found books can be taken, one copy at a time and never past a full inventory`() {
        val (first, second) = FoundBooks.BOOKS.keys.sorted()
        val book = FoundBooks.BOOKS.getValue(first)
        assertNotNull(takeBook(player, inv, first))

        FoundBooks.add(player, book.id)
        assertNull(takeBook(player, inv, first))
        assertNotNull(takeBook(player, inv, first))
        assertNotNull(takeBook(player, inv, second))
        assertEquals(listOf(book.id), inv.filterNotNull().map(InvObj::id))

        inv.set(0, null)
        for (slot in inv.indices) inv.set(slot, InvObj("obj.beer"))
        assertNotNull(takeBook(player, inv, first))
        assertEquals(28, inv.count("obj.beer"))
    }

    @Test
    fun `every book has a bit of its own`() {
        for ((line, book) in FoundBooks.BOOKS) {
            assertFalse(FoundBooks.has(player, line)) { "${book.internalName} shares its bit" }
            FoundBooks.add(player, book.id)
            assertEquals(true, FoundBooks.has(player, line)) { book.internalName }
        }
    }

    private companion object {
        @BeforeAll
        fun installTransactions() {
            ServerCacheManager.init(240).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}

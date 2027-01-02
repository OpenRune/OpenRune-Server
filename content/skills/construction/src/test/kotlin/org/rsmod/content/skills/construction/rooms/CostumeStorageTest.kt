package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.types.InvScope
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.table.construction.ConstructionCostumeUnitRow
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Isolated
class CostumeStorageTest {
    private val actions = CostumeRoomActions(mockk(), mockk())

    @Test
    fun `withdrawing into a full backpack leaves the piece in storage`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val storage = player.inventory(STORAGE, size = STORAGE_SIZE)
        for (slot in 0 until BACKPACK_SIZE) backpack.set(slot, InvObj(FILLER))
        storage.set(0, InvObj(PIECE))

        val before = backpack.count(PIECE) + storage.count(PIECE)
        val moved = move(player, from = storage, into = backpack, obj = PIECE)

        assertFalse(moved, "a full backpack must refuse the withdrawal")
        assertEquals(1, storage.count(PIECE), "the piece must stay in storage")
        assertEquals(before, backpack.count(PIECE) + storage.count(PIECE))
        assertEquals(BACKPACK_SIZE, backpack.count(FILLER), "the backpack must be untouched")
    }

    @Test
    fun `withdrawing into a backpack with room moves exactly one`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val storage = player.inventory(STORAGE, size = STORAGE_SIZE)
        storage.set(0, InvObj(PIECE))

        val before = backpack.count(PIECE) + storage.count(PIECE)
        val moved = move(player, from = storage, into = backpack, obj = PIECE)

        assertTrue(moved)
        assertEquals(1, backpack.count(PIECE))
        assertEquals(0, storage.count(PIECE))
        assertEquals(before, backpack.count(PIECE) + storage.count(PIECE))
    }

    @Test
    fun `depositing into full storage leaves the piece in the backpack`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val storage = player.inventory(STORAGE, size = STORAGE_SIZE)
        for (slot in 0 until STORAGE_SIZE) storage.set(slot, InvObj(FILLER))
        backpack.set(0, InvObj(PIECE))

        val before = backpack.count(PIECE) + storage.count(PIECE)
        val moved = move(player, from = backpack, into = storage, obj = PIECE)

        assertFalse(moved, "full storage must refuse the deposit")
        assertEquals(1, backpack.count(PIECE), "the piece must stay in the backpack")
        assertEquals(before, backpack.count(PIECE) + storage.count(PIECE))
        assertTrue(
            storage.objs.all { it == InvObj(FILLER) },
            "stored pieces must be untouched",
        )
    }

    @Test
    fun `a refused move can be repeated without duplicating`() {
        val player = Player()
        val backpack = player.inventory("inv.inv", size = BACKPACK_SIZE)
        val storage = player.inventory(STORAGE, size = STORAGE_SIZE)
        for (slot in 0 until BACKPACK_SIZE) backpack.set(slot, InvObj(FILLER))
        storage.set(0, InvObj(PIECE))

        repeat(3) { move(player, from = storage, into = backpack, obj = PIECE) }

        assertEquals(1, backpack.count(PIECE) + storage.count(PIECE), "no duplication")
        assertEquals(1, storage.count(PIECE))
    }

    @Test
    fun `every storage in the cache is private and holds all the costumes it accepts`() {
        for ((storage, units) in ConstructionCostumeUnitRow.all().groupBy { it.storage }) {
            val type = ServerCacheManager.getInventory(storage)!!
            val accepted = units
                    .flatMap { it.costumes }
                    .toSet()
                    .flatMap(CostumeSets::of)
                    .flatMap { it.pieces }
                    .map { it.id }
                    .toSet()

            assertTrue(accepted.isNotEmpty(), "${type.gameval} accepts nothing")
            assertTrue(type.size >= accepted.size, "${type.gameval} is too small")
            assertEquals(InvScope.Perm, type.scope, type.gameval)
        }
    }

    private fun move(player: Player, from: Inventory, into: Inventory, obj: String): Boolean {
        val objId = ServerCacheManager.getItem(obj)!!.id
        var moved = false
        check(
            ProtectedAccessLauncher.withProtectedAccess(player, ProtectedAccessContextFactory.empty()) {
                moved = with(actions) { moveOne(from, into, objId) }
            }
        ) {
            "player busy"
        }
        return moved
    }

    private fun Player.inventory(name: String, size: Int): Inventory =
        Inventory(name, size).also { it.owner = this }

    private companion object {
        const val BACKPACK_SIZE = 28
        const val STORAGE_SIZE = 4
        const val STORAGE = "inv.poh_costume_room_armour_inv"
        const val PIECE = "obj.rune_platebody"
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

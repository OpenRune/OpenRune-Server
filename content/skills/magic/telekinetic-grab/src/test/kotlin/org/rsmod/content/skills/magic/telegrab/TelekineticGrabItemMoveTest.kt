package org.rsmod.content.skills.magic.telegrab

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.events.interact.ObjEvents
import org.rsmod.api.player.interact.ObjInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjEntity
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TelekineticGrabItemMoveTest {
    @Test
    fun `a grab moves the obj off the ground and into the inventory`() {
        val player = player()
        val ground = Ground(1)

        assertEquals(GrabResult.Grabbed, player.grabInto(MAP_PIECE.id(), 1, ground::take))
        assertEquals(0, ground.left)
        assertEquals(1, player.inv.count(MAP_PIECE))
    }

    @Test
    fun `a full inventory leaves the obj on the ground`() {
        val player = player()
        fill(player)
        val before = player.inv.objs.toList()
        val ground = Ground(1)

        assertEquals(GrabResult.NoRoom, player.grabInto(MAP_PIECE.id(), 1, ground::take))
        assertEquals(1, ground.left)
        assertEquals(before, player.inv.objs.toList())
    }

    @Test
    fun `an obj picked up while the grab is in flight is not duplicated`() {
        val player = player()
        val ground = Ground(0)

        assertEquals(GrabResult.Gone, player.grabInto(MAP_PIECE.id(), 1, ground::take))
        assertEquals(0, player.inv.count(MAP_PIECE))
    }

    @Test
    fun `two grabs of the same obj only land once`() {
        val player = player()
        val ground = Ground(1)

        assertEquals(GrabResult.Grabbed, player.grabInto(MAP_PIECE.id(), 1, ground::take))
        assertEquals(GrabResult.Gone, player.grabInto(MAP_PIECE.id(), 1, ground::take))
        assertEquals(1, player.inv.count(MAP_PIECE))
    }

    @Test
    fun `a stack that would pass the max stays on the ground`() {
        val player = player()
        player.inv[0] = InvObj(COINS, Int.MAX_VALUE)
        val ground = Ground(1)

        assertEquals(GrabResult.NoRoom, player.grabInto(COINS.id(), 1, ground::take))
        assertEquals(1, ground.left)
        assertEquals(Int.MAX_VALUE, player.inv.count(COINS))
    }

    @Test
    fun `objs whose take is scripted are not grabbed`() {
        val events = EventBus()
        events.subscribeSuspend<ProtectedAccess, ObjEvents.Op3>(
            ObjEvents.Op3::class.java,
            CRONDIS_CONTAINER.id().toLong(),
        ) {}
        val interactions = ObjInteractions(events)
        val container = ground(CRONDIS_CONTAINER)
        val mapPiece = ground(MAP_PIECE)
        assertTrue(interactions.hasScriptedTake(container, type(CRONDIS_CONTAINER)))
        assertFalse(interactions.hasScriptedTake(mapPiece, type(MAP_PIECE)))
    }

    private fun ground(obj: String): Obj =
        Obj(CoordGrid(3200, 3200), ObjEntity(obj.id(), 1, 0), creationCycle = 0, receiverId = 0)

    private fun type(obj: String) = checkNotNull(ServerCacheManager.getItem(obj.id()))

    private class Ground(var left: Int) {
        fun take(): Boolean {
            if (left == 0) return false
            left--
            return true
        }
    }

    private fun String.id(): Int = asRSCM()

    private fun fill(player: Player) {
        for (slot in 0 until 28) player.inv[slot] = InvObj("obj.black_bead", 1)
    }

    @OptIn(InternalApi::class)
    private fun player(): Player =
        Player().apply {
            uuid = 4343L
            slotId = 1
            assignUid()
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
            worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
        }

    companion object {
        private const val MAP_PIECE = "obj.mappart2"
        private const val COINS = "obj.coins"
        private const val CRONDIS_CONTAINER = "obj.toa_crondis_water_container"

        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}

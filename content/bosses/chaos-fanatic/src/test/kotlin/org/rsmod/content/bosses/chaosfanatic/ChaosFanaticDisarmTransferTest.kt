package org.rsmod.content.bosses.chaosfanatic

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.testing.random.SequenceRandom
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.NoopClient
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ChaosFanaticDisarmTransferTest {
    @Test
    fun `one free slot receives the weapon exactly once`() {
        val player = player(InvObj(WEAPON, 1), freeSlots = 1)

        repeat(2) { disarm(player) }

        assertNull(player.worn[Wearpos.RightHand.slot])
        assertEquals(InvObj(WEAPON, 1), player.inv[INV_SIZE - 1])
        assertEquals(1, player.inv.count(WEAPON))
        assertEquals(INV_SIZE - 1, player.inv.count(FILLER))
    }

    @Test
    fun `one free slot receives the whole thrown weapon stack`() {
        val player = player(InvObj(THROWN_WEAPON, 50), freeSlots = 1)

        repeat(2) { disarm(player) }

        assertNull(player.worn[Wearpos.RightHand.slot])
        assertEquals(InvObj(THROWN_WEAPON, 50), player.inv[INV_SIZE - 1])
        assertEquals(50, player.inv.count(THROWN_WEAPON))
        assertEquals(INV_SIZE - 1, player.inv.count(FILLER))
    }

    @Test
    fun `full inventory leaves the weapon equipped`() {
        assertNothingMoves(player(InvObj(WEAPON, 1), freeSlots = 0))
    }

    @Test
    fun `full inventory with a matching stack leaves the thrown weapon equipped`() {
        val player = player(InvObj(THROWN_WEAPON, 50), freeSlots = 0)
        player.inv.set(0, InvObj(THROWN_WEAPON, 10))

        assertNothingMoves(player)
    }

    @Test
    fun `stack overflow with a free slot leaves the thrown weapon equipped`() {
        val player = player(InvObj(THROWN_WEAPON, 50), freeSlots = 1)
        player.inv.set(0, InvObj(THROWN_WEAPON, Int.MAX_VALUE))

        assertNothingMoves(player)
    }

    private fun assertNothingMoves(player: Player) {
        val worn = player.worn.objs.toList()
        val inv = player.inv.objs.toList()

        disarm(player)

        assertEquals(worn, player.worn.objs.toList())
        assertEquals(inv, player.inv.objs.toList())
    }

    private fun disarm(player: Player) =
        WornUnequipOp(EventBus()).disarm(player, SequenceRandom())

    @OptIn(InternalApi::class)
    private fun player(weapon: InvObj, freeSlots: Int): Player =
        Player().apply {
            client = NoopClient
            uuid = 603L
            observerUUID = 603L
            slotId = 1
            assignUid()
            coords = CoordGrid(2978, 3845, 0)
            statMap.setCurrentLevel("stat.hitpoints", 99)
            inv = inventory("inv.inv", INV_SIZE)
            worn = inventory("inv.worn", WORN_SIZE)
            worn.set(Wearpos.RightHand.slot, weapon)
            for (slot in 0 until INV_SIZE - freeSlots) {
                inv.set(slot, InvObj(FILLER, 1))
            }
        }

    private fun inventory(type: String, size: Int) =
        Inventory(checkNotNull(ServerCacheManager.getInventory(type.asRSCM())), arrayOfNulls(size))

    companion object {
        private const val INV_SIZE = 28
        private const val WORN_SIZE = 14
        private const val WEAPON = "obj.rune_scimitar"
        private const val THROWN_WEAPON = "obj.rune_knife"
        private const val FILLER = "obj.beer"
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val storage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = storage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}

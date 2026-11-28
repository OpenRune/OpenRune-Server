package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.events.EventBus
import org.rsmod.game.client.Client
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class TemporossShantayPassTest {
    @Test
    fun `buying a pass consumes five coins and adds one pass`() {
        val fixture = Fixture()
        fixture.player.inv[0] = InvObj("obj.coins", 5)

        assertEquals(ShantayPassPurchase.BOUGHT, fixture.player.buyShantayPass())
        assertEquals(0, fixture.player.inv.count("obj.coins"))
        assertEquals(1, fixture.player.inv.count("obj.shantay_pass"))
    }

    @Test
    fun `buying a pass with fewer than five coins changes nothing`() {
        val fixture = Fixture()
        fixture.player.inv[0] = InvObj("obj.coins", 4)
        val before = fixture.player.inv.objs.toList()

        assertEquals(
            ShantayPassPurchase.NOT_ENOUGH_COINS,
            fixture.player.buyShantayPass(),
        )
        assertEquals(before, fixture.player.inv.objs.toList())
    }

    @Test
    fun `a full inventory with spare coins refuses the purchase`() {
        val fixture = Fixture()
        fixture.fill()
        fixture.player.inv[0] = InvObj("obj.coins", 10)
        val before = fixture.player.inv.objs.toList()

        assertEquals(ShantayPassPurchase.NO_SPACE, fixture.player.buyShantayPass())
        assertEquals(before, fixture.player.inv.objs.toList())
    }

    @Test
    fun `a full inventory with exactly five coins frees the coin slot for the pass`() {
        val fixture = Fixture()
        fixture.fill()
        fixture.player.inv[0] = InvObj("obj.coins", 5)

        assertEquals(ShantayPassPurchase.BOUGHT, fixture.player.buyShantayPass())
        assertEquals(0, fixture.player.inv.count("obj.coins"))
        assertEquals(1, fixture.player.inv.count("obj.shantay_pass"))
    }

    @Test
    fun `an existing pass stack merges in a full inventory`() {
        val fixture = Fixture()
        fixture.fill()
        fixture.player.inv[0] = InvObj("obj.coins", 5)
        fixture.player.inv[1] = InvObj("obj.shantay_pass", 1)

        assertEquals(ShantayPassPurchase.BOUGHT, fixture.player.buyShantayPass())
        assertEquals(0, fixture.player.inv.count("obj.coins"))
        assertEquals(2, fixture.player.inv.count("obj.shantay_pass"))
    }

    @Test
    fun `pass stack overflow leaves the coins untouched`() {
        val fixture = Fixture()
        fixture.player.inv[0] = InvObj("obj.coins", 5)
        fixture.player.inv[1] = InvObj("obj.shantay_pass", Int.MAX_VALUE)
        val before = fixture.player.inv.objs.toList()

        assertEquals(ShantayPassPurchase.NO_SPACE, fixture.player.buyShantayPass())
        assertEquals(before, fixture.player.inv.objs.toList())
    }

    private class Fixture {
        private val client = RecordingClient()
        val player =
            Player().apply {
                this.client = this@Fixture.client
                uuid = 892L
                slotId = 1
                assignUid()
                coords = CoordGrid(3150, 2832, 0)
                currentMapClock = 100
                processedMapClock = 100
                inv = inventory("inv.inv", 28)
                worn = inventory("inv.worn", 14)
            }

        fun fill() {
            for (slot in player.inv.indices) {
                player.inv[slot] = InvObj("obj.bronze_dagger", 1)
            }
        }

        private fun inventory(name: String, size: Int) =
            Inventory(
                checkNotNull(ServerCacheManager.getInventory(name.asRSCM())),
                arrayOfNulls(size),
            )
    }

    private class RecordingClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val restored = mutableListOf<() -> Unit>()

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

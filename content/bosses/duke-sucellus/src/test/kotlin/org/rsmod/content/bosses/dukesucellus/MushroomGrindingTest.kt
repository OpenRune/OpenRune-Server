package org.rsmod.content.bosses.dukesucellus

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.mockk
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
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MushroomGrindingTest {
    @Test
    fun `a full pack preserves stacked mushrooms when a new powder stack cannot fit`() {
        for ((mushroom, powder) in MUSHROOMS) {
            val player = player()
            fill(player)
            player.inv[0] = InvObj(mushroom, 2)
            val before = player.inv.objs.toList()

            grind(player, mushroom, powder)

            assertEquals(before, player.inv.objs.toList())
        }
    }

    @Test
    fun `a full pack can add powder to an existing stack`() {
        for ((mushroom, powder) in MUSHROOMS) {
            val player = player()
            fill(player)
            player.inv[0] = InvObj(mushroom, 2)
            player.inv[1] = InvObj(powder, 10)

            grind(player, mushroom, powder)

            assertEquals(1, player.inv.count(mushroom))
            assertEquals(11, player.inv.count(powder))
            assertEquals(26, player.inv.count(FILLER))
        }
    }

    @Test
    fun `the last mushroom frees a slot for powder in a full pack`() {
        for ((mushroom, powder) in MUSHROOMS) {
            val player = player()
            fill(player)
            player.inv[0] = InvObj(mushroom, 1)

            grind(player, mushroom, powder)

            assertEquals(0, player.inv.count(mushroom))
            assertEquals(1, player.inv.count(powder))
            assertEquals(27, player.inv.count(FILLER))
        }
    }

    @Test
    fun `powder overflow rolls back the mushroom consumption`() {
        for ((mushroom, powder) in MUSHROOMS) {
            val player = player()
            player.inv[0] = InvObj(mushroom, 2)
            player.inv[1] = InvObj(powder, Int.MAX_VALUE)
            val before = player.inv.objs.toList()

            grind(player, mushroom, powder)

            assertEquals(before, player.inv.objs.toList())
        }
    }

    @Test
    fun `repeated grinding cannot produce powder after the mushrooms run out`() {
        for ((mushroom, powder) in MUSHROOMS) {
            val player = player()
            player.inv[0] = InvObj(mushroom, 1)

            repeat(2) { grind(player, mushroom, powder) }

            assertEquals(0, player.inv.count(mushroom))
            assertEquals(1, player.inv.count(powder))
        }
    }

    private fun fill(player: Player) {
        for (slot in 0 until INV_SIZE) player.inv[slot] = InvObj(FILLER, 1)
    }

    @OptIn(InternalApi::class)
    private fun player(): Player = Player().apply {
        client = mockk(relaxed = true)
        uuid = 4242L
        slotId = 1
        assignUid()
        inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(INV_SIZE))
        worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
    }

    private fun grind(player: Player, mushroom: String, powder: String) {
        val script = DukeSucellusInstance(mockk(), mockk(), mockk(), mockk(), mockk())
        val access = ProtectedAccess(player, GameCoroutine(), ProtectedAccessContextFactory.empty())
        val method = DukeSucellusInstance::class.java.getDeclaredMethod(
            "grind", ProtectedAccess::class.java, String::class.java, String::class.java, String::class.java,
        ).apply { isAccessible = true }
        method.invoke(script, access, mushroom, powder, "You grind the mushroom into dust.")
    }

    companion object {
        private const val INV_SIZE = 28
        private const val FILLER = "obj.pestle_and_mortar"
        private val MUSHROOMS = listOf(
            "obj.duke_sucellus_mushroom_3" to "obj.duke_sucellus_mushroom_3_ground",
            "obj.duke_sucellus_mushroom_1" to "obj.duke_sucellus_mushroom_1_ground",
        )
        private val RESTORED = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = oldStorage }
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

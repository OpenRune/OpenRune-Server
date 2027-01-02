package org.rsmod.content.other.sandstorm

import dev.openrune.ServerCacheManager
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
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
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SandstormPurchaseTest {
    @Test
    fun `exact payment frees the coin slot for noted sand only once`() {
        val (player, access) = fullInventory(coins = 50)
        val expected = player.inv.objs.copyOf().apply { this[0] = InvObj("obj.cert_bucket_sand") }

        assertEquals(1, access.withdrawSand(1))
        assertEquals(0, access.withdrawSand(1))
        assertEquals(expected.toList(), player.inv.objs.toList())
        assertEquals(0, player.sandstormBucketsEmpty)
        assertEquals(0, player.sandstormBucketsSand)
    }

    @Test
    fun `a remaining coin leaves the full inventory and stored balances unchanged`() {
        val (player, access) = fullInventory(coins = 51)

        assertRejected(player, access)
    }

    @Test
    fun `a maximum noted sand stack leaves payment and stored balances unchanged`() {
        val (player, access) = fullInventory(coins = 50)
        player.inv.set(1, InvObj("obj.cert_bucket_sand", Int.MAX_VALUE))

        assertRejected(player, access)
    }

    private fun assertRejected(player: Player, access: ProtectedAccess) {
        val before = player.inv.objs.toList()

        assertEquals(0, access.withdrawSand(1))
        assertEquals(before, player.inv.objs.toList())
        assertEquals(1, player.sandstormBucketsEmpty)
        assertEquals(1, player.sandstormBucketsSand)
    }

    @OptIn(InternalApi::class)
    private fun fullInventory(coins: Int): Pair<Player, ProtectedAccess> {
        val coroutine = GameCoroutine("sandstorm-purchase-test")
        val player =
            Player().apply {
                client = mockk(relaxed = true)
                inv = Inventory("inv.inv", 28)
                activeCoroutine = coroutine
                inv.set(0, InvObj("obj.coins", coins))
                for (slot in 1 until inv.size) {
                    inv.set(slot, InvObj("obj.spade"))
                }
                sandstormBucketsEmpty = 1
                sandstormBucketsSand = 1
            }
        val access = ProtectedAccess(player, coroutine, ProtectedAccessContextFactory.empty())
        return player to access
    }

    companion object {
        private val RESTORE = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val previous = field.get(null)
                RESTORE += { field.set(null, previous) }
            }
            val previousStorage = InvVirtualStorageHolder.instance
            RESTORE += { InvVirtualStorageHolder.instance = previousStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORE.asReversed().forEach { it() }
            RESTORE.clear()
        }
    }
}

package org.rsmod.content.interfaces.bank

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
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
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PlatinumExchangeTest {
    @Test
    fun `coins convert in thousands and leave the remainder`() {
        val player = player(InvObj(COINS, 5_999))
        assertEquals(5, player.coinsToPlatinum())
        assertEquals(999, player.held(COINS))
        assertEquals(5, player.held(PLATINUM))
        assertEquals(0, player.coinsToPlatinum())
        assertEquals(999, player.held(COINS))
    }

    @Test
    fun `stacks away from the first slot convert without touching other items`() {
        val player = player()
        player.inv.set(2, InvObj("obj.spade"))
        player.inv.set(10, InvObj(COINS, 5_250))
        player.inv.set(20, InvObj("obj.cert_oak_logs", 40))

        assertEquals(5, player.coinsToPlatinum())
        assertEquals(250, player.held(COINS))
        assertEquals(5, player.held(PLATINUM))
        assertEquals(5, player.platinumToCoins())
        assertEquals(5_250, player.held(COINS))
        assertEquals(0, player.held(PLATINUM))

        assertEquals(InvObj("obj.spade"), player.inv[2])
        assertEquals(InvObj("obj.cert_oak_logs", 40), player.inv[20])
        assertEquals(25, player.inv.freeSpace())
    }

    @Test
    fun `a full inventory allows only exchanges that free or share a slot`() {
        val clean = player(InvObj(COINS, 5_000)).fill()
        assertEquals(5, clean.coinsToPlatinum())
        assertEquals(5, clean.platinumToCoins())
        assertEquals(5_000, clean.held(COINS))

        val remainder = player(InvObj(COINS, 5_001)).fill()
        val before = remainder.inv.objs.toList()
        assertEquals(0, remainder.coinsToPlatinum())
        assertEquals(before, remainder.inv.objs.toList())

        val stacked = player(InvObj(COINS, 5_001), InvObj(PLATINUM, 2)).fill()
        assertEquals(5, stacked.coinsToPlatinum())
        assertEquals(7, stacked.held(PLATINUM))
        assertEquals(1, stacked.held(COINS))
    }

    @Test
    fun `conversions stop at a full stack and keep the rest`() {
        val tokens = player(InvObj(COINS, 9_000), InvObj(PLATINUM, Int.MAX_VALUE - 4))
        assertEquals(4, tokens.coinsToPlatinum())
        assertEquals(5_000, tokens.held(COINS))
        assertEquals(Int.MAX_VALUE, tokens.held(PLATINUM))
        assertEquals(0, tokens.coinsToPlatinum())

        val coins = player(InvObj(PLATINUM, 10), InvObj(COINS, Int.MAX_VALUE - 3_500))
        assertEquals(3, coins.platinumToCoins())
        assertEquals(7, coins.held(PLATINUM))
        assertEquals(Int.MAX_VALUE - 500, coins.held(COINS))
        assertEquals(0, coins.platinumToCoins())
        assertEquals(7, coins.held(PLATINUM))
    }

    @Test
    fun `more tokens than a coin stack can hold need a slot for the coins`() {
        val full = player(InvObj(PLATINUM, 3_000_000)).fill()
        val before = full.inv.objs.toList()
        assertEquals(0, full.platinumToCoins())
        assertEquals(before, full.inv.objs.toList())

        val player = player(InvObj(PLATINUM, 3_000_000))
        assertEquals(2_147_483, player.platinumToCoins())
        assertEquals(2_147_483_000, player.held(COINS))
        assertEquals(3_000_000 - 2_147_483, player.held(PLATINUM))
    }

    @Test
    fun `nothing is created when the currency is already gone`() {
        val player = player()
        assertEquals(0, player.coinsToPlatinum())
        assertEquals(0, player.platinumToCoins())
        assertEquals(28, player.inv.freeSpace())
    }

    private fun Player.held(obj: String): Int = inv.physicalCount(obj)

    private fun Player.fill(): Player = apply {
        for (slot in inv.indices) if (inv[slot] == null) inv.set(slot, InvObj("obj.spade"))
    }

    @OptIn(InternalApi::class)
    private fun player(vararg objs: InvObj) = Player().apply {
        client = SilentClient()
        uuid = 893L
        slotId = 1
        assignUid()
        val type = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
        inv = Inventory(type, arrayOfNulls(28))
        objs.forEachIndexed { slot, obj -> inv.set(slot, obj)}
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val COINS = "obj.coins"
        private const val PLATINUM = "obj.platinum"
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic @BeforeAll fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name)
                field.isAccessible = true
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic @AfterAll fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}

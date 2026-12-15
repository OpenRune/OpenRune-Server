package org.rsmod.content.bosses.yama

import dev.openrune.ServerCacheManager
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InternalApi::class)
internal class YamaInvFixture {
    val player =
        Player().apply {
            client = NoopClient()
            uuid = 105L
            slotId = 1
            assignUid()
            inv = invMap.getOrPut("inv.inv")
            worn = invMap.getOrPut("inv.worn")
        }
    val access =
        ProtectedAccess(
            player,
            GameCoroutine("yama-inv-test"),
            ProtectedAccessContextFactory.empty().copy(getEventBus = { EventBus() }),
        )

    fun count(obj: String) = player.inv.count(obj)

    fun give(obj: String, count: Int = 1) {
        val type = checkNotNull(ServerCacheManager.getItem(InvObj(obj).id))
        if (type.stackable) {
            player.inv[player.inv.objs.indexOfFirst { it == null }] = InvObj(obj, count)
        } else {
            repeat(count) { player.inv[player.inv.objs.indexOfFirst { it == null }] = InvObj(obj) }
        }
    }

    fun fill() {
        for (i in 0 until player.inv.size) player.inv[i] = InvObj("obj.black_bead")
    }

    fun bank(obj: String) {
        player.invMap.getOrPut("inv.bank")[0] = InvObj(obj)
    }

    fun unbank() {
        player.invMap.getOrPut("inv.bank")[0] = null
    }

    fun snapshot() = player.inv.objs.toList()

    private class NoopClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val restored = mutableListOf<() -> Unit>()

        fun installCache() {
            ServerCacheManager.init(242).close()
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

        fun restoreCache() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}

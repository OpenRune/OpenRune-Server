package org.rsmod.content.bosses.yama

import dev.openrune.ServerCacheManager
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
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.DefaultGameRandom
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
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class YamaDossierTest {
    private val d = YamaDossier
    private val random = DefaultGameRandom(7L)

    @Test
    fun `opening swaps exactly one dossier for the whole reward`() {
        val f = Fixture()
        f.give(d.DOSSIER, 2)
        assertTrue(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(1, f.count(d.DOSSIER))
        assertEquals(3, f.count(CONTRACT))
    }

    @Test
    fun `too little room refuses before rolling and keeps the dossier`() {
        val f = Fixture()
        f.fill()
        f.player.inv[0] = InvObj(d.DOSSIER)
        f.player.inv[1] = null
        val before = f.snapshot()
        var rolled = false
        assertFalse(d.open(f.access) { rolled = true; InvObj(CONTRACT, 1) })
        assertFalse(rolled)
        assertEquals(before, f.snapshot())
        f.player.inv[2] = null
        assertTrue(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(0, f.count(d.DOSSIER))
        assertEquals(3, f.count(CONTRACT))
    }

    @Test
    fun `no dossier or a second click on the last one changes nothing`() {
        val f = Fixture()
        assertFalse(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(0, f.count(CONTRACT))
        f.give(d.DOSSIER)
        assertTrue(d.open(f.access) { InvObj(CONTRACT, 3) })
        val after = f.snapshot()
        assertFalse(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(after, f.snapshot())
    }

    @Test
    fun `scroll stack overflow rolls back and leaves the pity unspent`() {
        val f = Fixture()
        VarPlayerIntMapSetter.set(f.player, KILLS, 150)
        f.give(d.DOSSIER)
        f.give(d.SCROLLS, Int.MAX_VALUE - 10)
        val before = f.snapshot()
        assertFalse(d.open(f.access) { InvObj(d.SCROLLS, 15) })
        assertEquals(before, f.snapshot())
        assertTrue(d.ritePityDue(f.player))
    }

    @Test
    fun `rite pity is due once from 100 kills and only while the rite is unowned and unused`() {
        val f = Fixture()
        VarPlayerIntMapSetter.set(f.player, KILLS, 99)
        assertFalse(d.ritePityDue(f.player))
        VarPlayerIntMapSetter.set(f.player, KILLS, 100)
        assertTrue(d.ritePityDue(f.player))
        assertEquals(InvObj(d.RITE), d.roll(f.player, random))

        f.bank(d.RITE)
        assertFalse(d.ritePityDue(f.player))
        f.unbank()
        VarPlayerIntMapSetter.set(f.player, RITE_USED, 1)
        assertFalse(d.ritePityDue(f.player))
        VarPlayerIntMapSetter.set(f.player, RITE_USED, 0)

        f.give(d.DOSSIER)
        assertTrue(d.open(f.access) { InvObj(d.RITE) })
        assertEquals(1, f.count(d.RITE))
        f.player.inv[f.player.inv.objs.indexOfFirst { it != null }] = null
        assertFalse(d.ritePityDue(f.player))
    }

    @Test
    fun `a rolled rite becomes 15 to 18 scrolls when owned or used`() {
        val f = Fixture()
        val rite = InvObj(d.RITE)
        assertEquals(rite, d.resolveRite(f.player, rite, random))
        f.bank(d.RITE)
        assertScrolls(d.resolveRite(f.player, rite, random))
        f.unbank()
        VarPlayerIntMapSetter.set(f.player, RITE_USED, 1)
        assertScrolls(d.resolveRite(f.player, rite, random))
        val contract = InvObj(CONTRACT, 3)
        assertEquals(contract, d.resolveRite(f.player, contract, random))
    }

    private fun assertScrolls(obj: InvObj) {
        assertEquals(InvObj(d.SCROLLS, obj.count), obj)
        assertTrue(obj.count in 15..18)
    }

    private class Fixture {
        @OptIn(InternalApi::class)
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
                GameCoroutine("yama-dossier-test"),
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
    }

    private class NoopClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val CONTRACT = "obj.yama_2h_contract"
        private const val KILLS = "varp.total_yama_kills"
        private const val RITE_USED = "varbit.death_charge_scroll_used"

        private val restored = mutableListOf<() -> Unit>()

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

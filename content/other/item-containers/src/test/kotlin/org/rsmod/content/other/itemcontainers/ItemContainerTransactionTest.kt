package org.rsmod.content.other.itemcontainers

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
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
import org.rsmod.coroutine.GameCoroutine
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
class ItemContainerTransactionTest {
    @Test
    fun `fill stores up to capacity per obj and leaves the rest in the inventory`() {
        val f = Fixture()
        f.give(OPAL, 7)
        f.give(JADE, 2)
        f.give(SAPPHIRE, 3)
        f.give(POUCH)
        f.exec { fillContainer(pouch) }
        assertEquals(2, f.count(OPAL))
        assertEquals(0, f.count(JADE))
        assertEquals(3, f.count(SAPPHIRE))
        assertEquals(5, pouch.stored(f.player, pouch.slot(OPAL)!!))
        assertEquals(2, pouch.stored(f.player, pouch.slot(JADE)!!))
        f.assertConserved(OPAL to 7, JADE to 2, SAPPHIRE to 3)
    }

    @Test
    fun `filling a full container moves nothing`() {
        val f = Fixture()
        f.give(OPAL, 6)
        f.exec { fillContainer(pouch) }
        val before = f.snapshot()
        f.exec { fillContainer(pouch) }
        assertEquals(before, f.snapshot())
        f.assertConserved(OPAL to 6)
    }

    @Test
    fun `empty only takes out what fits and keeps the rest stored`() {
        val f = Fixture()
        f.give(DIAMOND, 4)
        f.exec { fillContainer(bag) }
        f.fillWith(SPADE, freeSlots = 3)
        f.exec { emptyContainer(bag) }
        assertEquals(3, f.count(DIAMOND))
        assertEquals(1, bag.stored(f.player, bag.slot(DIAMOND)!!))
        f.assertConserved(DIAMOND to 4)
    }

    @Test
    fun `empty into a full inventory changes nothing`() {
        val f = Fixture()
        f.give(RUBY, 2)
        f.exec { fillContainer(bag) }
        f.fillWith(SPADE, freeSlots = 0)
        val before = f.snapshot()
        f.exec { emptyContainer(bag) }
        assertEquals(before, f.snapshot())
        f.assertConserved(RUBY to 2)
    }

    @Test
    fun `repeated fill and empty clicks conserve every obj`() {
        val f = Fixture()
        f.give(OPAL, 3)
        f.give(EMERALD, 4)
        repeat(3) {
            f.exec { fillContainer(sack) }
            f.exec { fillContainer(sack) }
            f.exec { emptyContainer(sack) }
            f.exec { emptyContainer(sack) }
        }
        assertEquals(3, f.count(OPAL))
        assertEquals(4, f.count(EMERALD))
        assertEquals(0, sack.total(f.player))
    }

    @Test
    fun `an upgraded container keeps what the previous tier held`() {
        val f = Fixture()
        f.give(OPAL, 5)
        f.exec { fillContainer(pouch) }
        f.give(OPAL, 5)
        f.exec { fillContainer(satchel) }
        assertEquals(10, satchel.stored(f.player, satchel.slot(OPAL)!!))
        f.give(EMERALD, 2)
        f.exec { fillContainer(bag) }
        assertEquals(10, sack.stored(f.player, sack.slot(OPAL)!!))
        assertEquals(2, sack.stored(f.player, sack.slot(EMERALD)!!))
        f.assertConserved(OPAL to 10, EMERALD to 2)
    }

    @Test
    fun `an uncommitted add stores nothing until it commits`() {
        val f = Fixture()
        f.give(BAG_OPEN)
        f.fillWith(SPADE, freeSlots = 0)
        f.exec {
            val add = invAdd(inv, SAPPHIRE, 1, autoCommit = false)
            assertTrue(add.success)
            f.assertConserved(SAPPHIRE to 0)
            add.commitAll()
        }
        assertEquals(1, bag.stored(f.player, bag.slot(SAPPHIRE)!!))
        f.assertConserved(SAPPHIRE to 1)
    }

    @Test
    fun `an add that only partly fits in the container is all or nothing`() {
        val f = Fixture()
        f.give(BAG_OPEN)
        bag.add(f.player, bag.slot(SAPPHIRE)!!, bag.capacity - 1)
        f.fillWith(SPADE, freeSlots = 0)
        f.exec { assertTrue(invAdd(inv, SAPPHIRE, 2).failure) }
        f.assertConserved(SAPPHIRE to bag.capacity - 1)

        f.remove(SPADE)
        f.exec { assertEquals(2, invAdd(inv, SAPPHIRE, 2).completed()) }
        assertEquals(1, f.count(SAPPHIRE))
        f.assertConserved(SAPPHIRE to bag.capacity + 1)
    }

    @Test
    fun `open container catches incoming objs it has room for`() {
        val f = Fixture()
        f.give(BAG_OPEN)
        f.exec { invAdd(inv, SAPPHIRE, 1); true }
        assertEquals(0, f.count(SAPPHIRE))
        assertEquals(1, bag.stored(f.player, bag.slot(SAPPHIRE)!!))
        f.exec { invAdd(inv, OPAL, 1); true }
        assertEquals(1, f.count(OPAL))
    }

    @Test
    fun `closed or full containers let incoming objs through`() {
        val f = Fixture()
        f.give(BAG)
        assertNull(ItemContainers.openAccepting(f.player, SAPPHIRE))
        f.remove(BAG)
        f.give(BAG_OPEN)
        assertSame(bag, ItemContainers.openAccepting(f.player, SAPPHIRE))
        bag.add(f.player, bag.slot(SAPPHIRE)!!, bag.capacity)
        assertNull(ItemContainers.openAccepting(f.player, SAPPHIRE))
        f.exec { invAdd(inv, SAPPHIRE, 1); true }
        assertEquals(1, f.count(SAPPHIRE))
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val coroutine = GameCoroutine("item-container-test")
        private val context =
            ProtectedAccessContextFactory.empty().copy(getEventBus = { EventBus() })
        val player =
            Player().apply {
                client = SilentClient()
                uuid = 801L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                        arrayOfNulls(28),
                    )
            }

        fun count(obj: String): Int = player.inv.count(obj)

        fun give(obj: String, count: Int = 1) {
            repeat(count) { player.inv.set(player.inv.indices.first { player.inv[it] == null }, InvObj(obj)) }
        }

        fun remove(obj: String) {
            player.inv.set(player.inv.indices.first { player.inv[it]?.id == obj.asRSCM() }, null)
        }

        fun fillWith(obj: String, freeSlots: Int) {
            val empty = player.inv.indices.filter { player.inv[it] == null }
            empty.drop(freeSlots).forEach { player.inv.set(it, InvObj(obj))}
        }

        fun snapshot(): List<Pair<Int, Int>> =
            player.inv.indices.mapNotNull { player.inv[it]?.let { obj -> obj.id to obj.count } }.sortedBy { it.first }

        fun assertConserved(vararg expected: Pair<String, Int>) {
            for ((obj, total) in expected) {
                val stored = ItemContainers.all.flatMap { it.slots }.distinct().filter { it.obj == obj }
                    .sumOf { player.vars[it.varbit] }
                assertEquals(total, count(obj) + stored, obj)
            }
        }

        fun exec(action: suspend ProtectedAccess.() -> Any) {
            var outcome: Result<Any>? = null
            player.activeCoroutine = coroutine
            val access = ProtectedAccess(player, coroutine, context)
            val body: suspend () -> Any = { access.action() }
            body.startCoroutine(
                object : Continuation<Any> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Any>) {
                        outcome = result
                    }
                }
            )
            checkNotNull(outcome) { "Action suspended" }.getOrThrow()
        }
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
        private const val OPAL = "obj.uncut_opal"
        private const val JADE = "obj.uncut_jade"
        private const val SAPPHIRE = "obj.uncut_sapphire"
        private const val EMERALD = "obj.uncut_emerald"
        private const val RUBY = "obj.uncut_ruby"
        private const val DIAMOND = "obj.uncut_diamond"
        private const val SPADE = "obj.spade"
        private const val POUCH = "obj.gem_pouch"
        private const val BAG = "obj.gem_bag"
        private const val BAG_OPEN = "obj.gem_bag_open"

        private val pouch
            get() = checkNotNull(ItemContainers.forObj(POUCH))

        private val satchel
            get() = checkNotNull(ItemContainers.forObj("obj.gem_satchel"))

        private val bag
            get() = checkNotNull(ItemContainers.forObj(BAG))

        private val sack
            get() = checkNotNull(ItemContainers.forObj("obj.gem_sack"))

        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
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
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(setOf(ItemContainerStorageHook())))) {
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

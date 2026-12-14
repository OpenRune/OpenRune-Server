package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class CookingAssemblyTest {
    @Test
    fun `full packs preserve both ingredients and every container`() {
        for ((water, _) in WATER_SOURCES) {
            val f = doughFixture(water, ingredients = 1, occupied = 28)
            val before = f.snapshot()
            f.open()
            f.select("component.skillmulti:a", 1)
            assertEquals(before, f.snapshot(), water)
            assertTrue(f.messages.filterIsInstance<MessageGame>().isEmpty(), water)
        }
    }

    @Test
    fun `one free slot produces each selected dough and both matching containers once`() {
        for ((water, empty) in WATER_SOURCES) {
            for ((button, dough) in DOUGHS) {
                val f = doughFixture(water, ingredients = 1, occupied = 27)
                f.open()
                f.select(button, 1)
                assertEquals(
                    mapOf(dough to 1, "obj.pot_empty" to 1, empty to 1, "obj.spade" to 25),
                    f.snapshot(),
                )
                assertEquals(1, f.messages.filterIsInstance<MessageGame>().size)
            }
        }
    }

    @Test
    fun `bulk selection stops at output capacity and retries cannot consume the remainder`() {
        val f = doughFixture("obj.jug_water", ingredients = 3, occupied = 26)
        f.open()
        f.select("component.skillmulti:b", 3)
        val expected = mapOf(
            "obj.pot_flour" to 1, "obj.jug_water" to 1, "obj.pastry_dough" to 2,
            "obj.pot_empty" to 2, "obj.jug_empty" to 2, "obj.spade" to 20,
        )
        assertEquals(expected, f.snapshot())
        assertEquals(1, f.messages.filterIsInstance<MessageGame>().size)
        f.open()
        f.select("component.skillmulti:b", 1)
        assertEquals(expected, f.snapshot())
        assertEquals(1, f.messages.filterIsInstance<MessageGame>().size)
    }

    @Test
    fun `ingredients removed while menu awaits cannot create outputs or consume the other input`() {
        for (missingSlot in 0..1) {
            val f = doughFixture("obj.bucket_water", ingredients = 1, occupied = 2)
            f.open()
            f.player.inv[missingSlot] = null
            val before = f.snapshot()
            f.select("component.skillmulti:c", 1)
            assertEquals(before, f.snapshot())
            assertTrue(f.messages.filterIsInstance<MessageGame>().isEmpty())
        }
    }

    @Test
    fun `slicing uses the freed pineapple slot and drops only excess rings`() {
        for (freeBefore in listOf(0, 2, 3)) {
            val repo = ObjRepository(MapClock(100), ObjRegistry(ZoneUpdateMap()))
            val f = pineappleFixture(repo, occupied = 28 - freeBefore)
            f.open()
            f.select("component.skillmulti:b", 1)

            val expectedInInventory = freeBefore + 1
            assertEquals(
                mapOf("obj.knife" to 1, "obj.spade" to 26 - freeBefore, "obj.pineapple_ring" to expectedInInventory),
                f.snapshot(),
            )
            val ground = repo.findAll(f.player.coords).toList()
            assertTrue(ground.all { it.type == "obj.pineapple_ring".asRSCM() })
            assertEquals(4 - expectedInInventory, ground.sumOf { it.count })
        }
    }

    @Test
    fun `dicing a pineapple produces one chunk even in a full pack`() {
        val repo = ObjRepository(MapClock(100), ObjRegistry(ZoneUpdateMap()))
        val f = pineappleFixture(repo, occupied = 28)
        f.open()
        f.select("component.skillmulti:a", 1)

        assertEquals(mapOf("obj.knife" to 1, "obj.spade" to 26, "obj.pineapple_chunks" to 1), f.snapshot())
        assertTrue(repo.findAll(f.player.coords).none())
    }

    @Test
    fun `a pineapple removed while choosing cannot produce rings`() {
        val repo = ObjRepository(MapClock(100), ObjRegistry(ZoneUpdateMap()))
        val f = pineappleFixture(repo, occupied = 2)
        f.open()
        f.player.inv[1] = null
        f.select("component.skillmulti:b", 1)

        assertEquals(mapOf("obj.knife" to 1), f.snapshot())
        assertTrue(repo.findAll(f.player.coords).none())
    }

    private fun doughFixture(water: String, ingredients: Int, occupied: Int) =
        Fixture(DoughMakingEvents(), "obj.pot_flour", water, ingredients, occupied)

    private fun pineappleFixture(repo: ObjRepository, occupied: Int) =
        Fixture(PizzaAssemblyEvents(repo), "obj.knife", "obj.pineapple", ingredients = 1, occupied)

    private class Fixture(
        script: PluginScript,
        private val first: String,
        private val second: String,
        ingredients: Int,
        occupied: Int,
    ) {
        val messages = mutableListOf<Any>()

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = RecordingClient(messages)
            uuid = 1L
            observerUUID = 1L
            slotId = 1
            assignUid()
            coords = CoordGrid(3200, 3200, 0)
            inv = Inventory(
                checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                arrayOfNulls(28),
            )
        }
        private val events = EventBus()
        private val coroutine = GameCoroutine("cooking-assembly-test")
        private val context = ProtectedAccessContextFactory.empty().copy(getEventBus = { events })
        private var outcome: Result<Unit>? = null

        init {
            with(script) {
                ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
            }
            repeat(ingredients) {
                player.inv[it * 2] = InvObj(first)
                player.inv[it * 2 + 1] = InvObj(second)
            }
            for (slot in ingredients * 2 until occupied) player.inv[slot] = InvObj("obj.spade")
        }

        fun snapshot(): Map<String, Int> = player.inv.objs.filterNotNull()
            .groupingBy { checkNotNull(ServerCacheManager.getItem(it.id)).internalName }
            .fold(0) { total, obj -> total + obj.count }

        fun open() {
            outcome = null
            player.activeCoroutine = coroutine
            val firstType = checkNotNull(ServerCacheManager.getItem(first.asRSCM()))
            val secondType = checkNotNull(ServerCacheManager.getItem(second.asRSCM()))
            val firstSlot = player.inv.objs.indexOfFirst { it?.id == firstType.id }
            val secondSlot = player.inv.objs.indexOfFirst { it?.id == secondType.id }
            val body: suspend () -> Unit = {
                val access = ProtectedAccess(player, coroutine, context)
                assertTrue(events.publish(access, HeldUEvents.Type(firstType, firstSlot, secondType, secondSlot)))
            }
            body.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { outcome = result }
            })
            outcome?.getOrThrow()
            assertTrue(coroutine.isAwaiting(ResumePauseButtonInput::class))
        }

        fun select(button: String, amount: Int) {
            coroutine.resumeWith(ResumePauseButtonInput(button, amount))
            checkNotNull(outcome).getOrThrow()
        }
    }

    private class RecordingClient(private val messages: MutableList<Any>) : Client<Any, Any> {
        override fun write(message: Any) { messages += message }
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val WATER_SOURCES = listOf(
            "obj.jug_water" to "obj.jug_empty",
            "obj.bucket_water" to "obj.bucket_empty",
            "obj.bowl_water" to "obj.bowl_empty",
        )
        private val DOUGHS = listOf(
            "component.skillmulti:a" to "obj.bread_dough",
            "component.skillmulti:b" to "obj.pastry_dough",
            "component.skillmulti:c" to "obj.pizza_base",
        )
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic @BeforeAll fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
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

        @JvmStatic @AfterAll fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}

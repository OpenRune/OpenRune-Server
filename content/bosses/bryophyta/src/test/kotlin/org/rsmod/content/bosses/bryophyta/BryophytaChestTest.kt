package org.rsmod.content.bosses.bryophyta

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvStackType
import dev.openrune.types.InventoryServerType
import dev.openrune.types.util.UncheckedType
import dtx.core.RollResult
import dtx.rs.RSDropTable
import io.mockk.every
import io.mockk.mockk
import jakarta.inject.Provider
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.drops.LootDelivery
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BryophytaChestTest {
    @Test
    fun `repeated clicks only consume one key and open the chest once`() {
        val f = Fixture()
        f.addKey()
        val chest = mockk<BoundLocInfo>()

        f.start(chest)
        assertFalse(f.isFinished)
        assertEquals(1, f.inventoryCount(MOSSY_KEY_ID))
        assertEquals(emptyList<Pair<Int, Int>>(), f.groundItems())

        f.clickWhileOpening(chest)
        assertEquals(1, f.inventoryCount(MOSSY_KEY_ID))
        assertEquals(emptyList<Pair<Int, Int>>(), f.groundItems())
        assertEquals(0, f.chestsOpened())

        f.finish()

        assertEquals(0, f.keyCount())
        assertEquals(0, f.inventoryCount(COINS_ID))
        assertEquals(listOf(COINS_ID to 100), f.groundItems())
        assertEquals(1, f.chestsOpened())
    }

    @Test
    fun `a key removed during the delay consumes nothing and drops no loot`() {
        val f = Fixture()
        f.addKey()
        val chest = mockk<BoundLocInfo>()

        f.start(chest)
        f.removeKey()
        f.finish()

        assertEquals(0, f.keyCount())
        assertEquals(0, f.chestsOpened())
        assertEquals(1, f.worldQueues.size)
        assertEquals(emptyList<Pair<Int, Int>>(), f.groundItems())
    }

    @Test
    fun `a full inventory still sends the whole chest roll to the ground`() {
        val f = Fixture()
        f.addKey()
        f.fillInventory()
        val chest = mockk<BoundLocInfo>()

        f.start(chest)
        f.finish()

        assertEquals(0, f.keyCount())
        assertEquals(1, f.chestsOpened())
        assertEquals(FILLER_COUNT, f.fillerCount())
        assertEquals(0, f.inventoryCount(COINS_ID))
        assertEquals(listOf(COINS_ID to 100), f.groundItems())
    }

    private class Fixture {
        private val coroutine = GameCoroutine("bryophyta-chest-test")
        private var result: Result<Unit>? = null
        private val context =
            ProtectedAccessContextFactory.empty().copy(
                getEventBus = { EventBus() },
                getAlignment = { TextAlignment() },
            )

        @OptIn(InternalApi::class)
        val player =
            Player().apply {
                this.client = SilentClient()
                uuid = 1L
                observerUUID = 1L
                slotId = 1
                assignUid()
                coords = CoordGrid(3229, 9934, 0)
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        InventoryServerType(size = 28, stack = InvStackType.Normal),
                        arrayOfNulls(28),
                    )
            }

        private val session =
            mockk<InstanceSession>().apply {
                every { id } returns InstanceId(1)
                every { key } returns "bryophyta"
            }
        private val instances =
            mockk<InstanceManager>(relaxed = true).apply {
                every { sessionForPlayer(player) } returns session
            }
        val worldQueues = WorldQueueList()
        private val deps = mockk<BossDeps>().apply { every { worldQueues } returns this@Fixture.worldQueues }
        private val locRepo = mockk<LocRepository>(relaxed = true)
        private val objRegistry = ObjRegistry(ZoneUpdateMap())
        private val objRepo = ObjRepository(MapClock(100), objRegistry)
        private val table = mockk<RSDropTable<Player, DropRollItem>>()
        private val dropRegistry =
            mockk<DropTableRegistry>().apply {
                every { forLoc(BRYOPHYTA_CHEST_CLOSED) } returns table
            }
        val loot =
            LootDelivery(
                areaChecker = mockk<AreaChecker>(relaxed = true),
                objRepo = objRepo,
                random = mockk<GameRandom>(relaxed = true),
                pets = mockk<PetRewards>().apply { every { give(any(), any()) } returns false },
                deathDropHooks = Provider { emptySet() },
                receiveHooks = Provider { emptySet() },
                eventBus = EventBus(),
            )

        private val script =
            BryophytaChest(
                deps = deps,
                instances = instances,
                locRepo = locRepo,
                dropRegistry = dropRegistry,
                loot = loot,
                aiPlayerInteractions = mockk<AiPlayerInteractions>(relaxed = true),
            )

        init {
            every { table.roll(player, any()) } returns RollResult.ListOf(listOf(DropRollItem(COINS, 100)))
        }

        val isFinished: Boolean
            get() = result != null

        fun addKey() {
            player.inv[0] = InvObj(MOSSY_KEY_ID, 1)
        }

        fun removeKey() {
            player.inv[0] = null
        }

        fun fillInventory() {
            for (slot in 1 until player.inv.size) {
                player.inv[slot] = InvObj(FILLER_ID, 1)
            }
        }

        fun keyCount(): Int = inventoryCount(MOSSY_KEY_ID)

        fun fillerCount(): Int = inventoryCount(FILLER_ID)

        fun inventoryCount(id: Int): Int =
            player.inv.filterNotNull().filter { it.id == id }.sumOf { it.count }

        fun groundItems(): List<Pair<Int, Int>> =
            objRegistry.findAll(player.coords).map { it.type to it.count }.toList()

        fun chestsOpened(): Int = player.vars["varp.bryophyta_chests_opened"]

        fun start(chest: BoundLocInfo) {
            result = null
            player.activeCoroutine = coroutine
            val access = ProtectedAccess(player, coroutine, context)
            val body: suspend () -> Unit = { with(script) { access.openChest(chest) } }
            body.startCoroutine(
                object : Continuation<Unit> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Unit>) {
                        this@Fixture.result = result
                    }
                }
            )
            result?.getOrThrow()
        }

        fun clickWhileOpening(chest: BoundLocInfo) {
            val immediate = GameCoroutine("bryophyta-chest-immediate")
            player.activeCoroutine = immediate
            val access = ProtectedAccess(player, immediate, context)
            var immediateResult: Result<Unit>? = null
            val body: suspend () -> Unit = { with(script) { access.openChest(chest) } }
            body.startCoroutine(
                object : Continuation<Unit> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Unit>) {
                        immediateResult = result
                    }
                }
            )
            assertNotNull(immediateResult, "second click should be rejected without suspending")
            immediateResult!!.getOrThrow()
        }

        fun finish() {
            player.activeCoroutine = coroutine
            repeat(20) {
                if (coroutine.isIdle) return
                player.currentMapClock++
                player.processedMapClock = player.currentMapClock
                coroutine.advance()
                result?.getOrThrow()
            }
            fail<Unit>("Chest interaction did not finish")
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

    private companion object {
        private const val COINS = "obj.coins"
        private const val MOSSY_KEY = "obj.mossy_key"
        private const val FILLER = "obj.bronze_sword"
        private const val FILLER_COUNT = 27
        private val MOSSY_KEY_ID by lazy { MOSSY_KEY.asRSCM(RSCMType.OBJ) }
        private val FILLER_ID by lazy { FILLER.asRSCM(RSCMType.OBJ) }
        private val COINS_ID by lazy { COINS.asRSCM(RSCMType.OBJ) }
        private val RESTORED = mutableListOf<() -> Unit>()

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
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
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

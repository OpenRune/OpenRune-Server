package org.rsmod.content.bosses.dukesucellus

import com.google.inject.Guice
import com.google.inject.Module
import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.region.InstanceAreaResolver
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcInfoProtocol
import org.rsmod.game.entity.npc.OpVisibility
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.region.Region
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DukeSucellusInventoryTest {
    enum class Entry {
        OtherInstanceOwned,
        NoInstanceSpace,
        OrbAvailable,
        OrbRemovedDuringPrompt,
    }

    @OptIn(InternalApi::class)
    @ParameterizedTest
    @EnumSource(Entry::class)
    fun `Duke spends an orb only for an accepted awakened entry`(entry: Entry) {
        val player = player().apply {
            coords = CoordGrid(3039, 6432, 0)
            currentMapClock = 100
            processedMapClock = 100
        }
        fill(player)
        player.inv.set(0, InvObj(ORB, 1))
        player.inv.set(1, InvObj(ORB, 1))
        val before = player.inv.objs.toList()
        val clock = MapClock(100)
        val events = EventBus()
        val context = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
        val region = Region(CoordGrid(10240, 64, 0), CoordGrid(10367, 191, 0), uid = 1, slot = 1)
        val collision = CollisionFlagMap()
        val source = ZoneKey.from(CoordGrid(3008, 6400, 0))
        for (x in 0 until 8) {
            for (z in 0 until 8) {
                val normal = ZoneKey(source.x + x, source.z + z, 0)
                val local = region.southWest.translate(x * 8, z * 8)
                region.registerZone(RegionZoneCopy(normal, 0, null), ZoneKey.from(local))
                collision.allocateIfAbsent(local.x, local.z, 0)
            }
        }
        val regions = mockk<RegionRepository>(relaxed = true) {
            every { add(any()) } returns region
        }
        val manager = InstanceManager(
            regions, mockk(relaxed = true), mockk(), events, InstanceAreaResolver(), clock, collision,
        )
        val registry = BossInstanceRegistry()
        val deps = mockk<BossDeps> { every { worldQueues } returns WorldQueueList() }
        val script = DukeSucellusInstance(registry, deps, mockk(relaxed = true), mockk(), mockk(), mockk(relaxed = true))
        Guice.createInjector(Module { binder ->
            binder.bind(InstanceManager::class.java).toInstance(manager)
            binder.bind(MapClock::class.java).toInstance(clock)
        }).injectMembers(script)
        with(script) { context.startup() }
        val spec = checkNotNull(registry.first())

        val accessContext = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getAlignment = { TextAlignment() },
            getCollision = { collision },
        )
        val enterInstance = DukeSucellusInstance::class.java.getDeclaredMethod(
            "enterInstance", ProtectedAccess::class.java, Continuation::class.java,
        ).apply { isAccessible = true }
        fun openPrompt(): GameCoroutine = player.launch {
            suspendCoroutineUninterceptedOrReturn<Unit> {
                enterInstance.invoke(script, ProtectedAccess(player, this, accessContext), it)
            }
        }.also { assertTrue(it.isAwaiting(ResumePauseButtonInput::class)) }

        fun answer(prompt: GameCoroutine, option: Int) {
            player.resumeActiveCoroutine(ResumePauseButtonInput("component.chatmenu:options", option))
            player.currentMapClock++
            player.processedMapClock++
            player.advanceActiveCoroutine()
            assertTrue(prompt.isIdle, "Entry must finish without a second answer.")
        }

        val rejection = when (entry) {
            Entry.OtherInstanceOwned -> {
                val other = manager.create(
                    player, "other-boss", spec.copy(spawnOnFirstJoin = true),
                    InstanceAccess.Private, clock.cycle,
                )
                assertTrue(other is InstanceManager.Result.Created)
                "You already have an active instance."
            }
            Entry.NoInstanceSpace -> {
                every { regions.add(any()) } returns null andThen region
                "No instance space available, try again shortly."
            }
            Entry.OrbAvailable, Entry.OrbRemovedDuringPrompt -> null
        }
        val prompt = openPrompt()
        if (entry == Entry.OrbRemovedDuringPrompt) {
            player.inv.set(0, null)
            player.inv.set(1, null)
        }
        answer(prompt, 1)
        if (rejection != null) {
            verify { player.client.write(match { it is MessageGame && it.message == rejection }) }
            assertEquals(before, player.inv.objs.toList())
            assertTrue(manager.sessionsForKey("duke_sucellus").isEmpty())
            assertNull(manager.sessionForPlayer(player))

            if (entry == Entry.OtherInstanceOwned) manager.cancelPendingEntry(player, clock.cycle)
            answer(openPrompt(), 2)
        }

        val session = checkNotNull(manager.sessionForPlayer(player))
        val boss = manager.npcsForInstance(session.id).single()
        val awakened = entry == Entry.OrbAvailable
        val expectedOrbs = when (entry) {
            Entry.OtherInstanceOwned, Entry.NoInstanceSpace -> 2
            Entry.OrbAvailable -> 1
            Entry.OrbRemovedDuringPrompt -> 0
        }
        assertEquals(expectedOrbs, player.inv.count(ORB))
        assertEquals(INV_SIZE - 2, player.inv.count(FILLER))
        assertEquals(if (awakened) 1 else 0, boss.vars["varn.awakened_state"])
        assertEquals(if (awakened) 1 else 0, boss.vars["varn.skip_killcount"])
    }

    @Test
    @OptIn(InternalApi::class)
    fun `late feeds preserve poison and the next fight starts without progress`() {
        for (awakened in listOf(false, true)) {
            val player = player()
            val info = mockk<NpcInfoProtocol>(relaxed = true)
            val npc = Npc("npc.duke_sucellus_asleep", CoordGrid(3036, 6452, 0)).apply {
                slotId = 1
                assignUid()
                infoProtocol = info
                if (awakened) vars["varn.awakened_state"] = 1
            }
            val queues = WorldQueueList()
            val deps = mockk<BossDeps>(relaxed = true)
            every { deps.worldQueues } returns queues
            every { deps.mapClock } returns MapClock()
            val manager = mockk<InstanceManager>()
            val instanceId = InstanceId(1)
            every { manager.instanceForNpc(npc) } returns instanceId
            every { manager.sessionForId(instanceId) } returns null
            val script = DukeSucellusInstance(mockk(), deps, mockk(), mockk(), mockk(relaxed = true), mockk(relaxed = true))
            InstanceScript::class.java.getDeclaredField("manager").apply { isAccessible = true }
                .set(script, manager)
            val access = ProtectedAccess(player, GameCoroutine(), ProtectedAccessContextFactory.empty())
            val required = if (awakened) 3 else 2

            with(script) { access.feed(npc) }
            fill(player)
            player.inv.set(0, InvObj(POISON, required + 2))
            repeat(required - 1) { with(script) { access.feed(npc) } }
            assertEquals(3, player.inv.count(POISON))
            assertEquals(0, queues.size)
            verify(exactly = 0) { info.toggleOps(OpVisibility.hideAll()) }

            with(script) { access.feed(npc) }
            repeat(2) { with(script) { access.feed(npc) } }
            assertEquals(2, player.inv.count(POISON))
            assertEquals(1, queues.size)
            verify(exactly = 1) { info.toggleOps(OpVisibility.hideAll()) }

            player.pendingLogout = true
            val wake = queues.iterator()
            val action = wake.next().action
            wake.remove()
            action()
            player.pendingLogout = false
            verify(exactly = 1) { info.toggleOps(OpVisibility.showAll()) }
            assertEquals("npc.duke_sucellus_awake", npc.visType.internalName)

            npc.launch {
                val npcAccess = StandardNpcAccess(npc, this, mockk())
                with(script) { npcAccess.dukeDeath() }
            }
            repeat(25) {
                npc.currentMapClock++
                npc.processedMapClock = npc.currentMapClock
                npc.advanceActiveCoroutine()
            }

            assertEquals("npc.duke_sucellus_asleep", npc.visType.internalName)
            with(script) { access.feed(npc) }
            assertEquals(1, player.inv.count(POISON))
            assertEquals(0, queues.size)
            with(script) { access.feed(npc) }
            assertEquals(0, player.inv.count(POISON))
            assertEquals(1, queues.size)
        }
    }

    @Test
    fun `a full pack preserves stacked mushrooms when a new powder stack cannot fit`() {
        for ((mushroom, powder) in MUSHROOMS) {
            val player = player()
            fill(player)
            player.inv.set(0, InvObj(mushroom, 2))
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
            player.inv.set(0, InvObj(mushroom, 2))
            player.inv.set(1, InvObj(powder, 10))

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
            player.inv.set(0, InvObj(mushroom, 1))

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
            player.inv.set(0, InvObj(mushroom, 2))
            player.inv.set(1, InvObj(powder, Int.MAX_VALUE))
            val before = player.inv.objs.toList()

            grind(player, mushroom, powder)

            assertEquals(before, player.inv.objs.toList())
        }
    }

    @Test
    fun `repeated grinding cannot produce powder after the mushrooms run out`() {
        for ((mushroom, powder) in MUSHROOMS) {
            val player = player()
            player.inv.set(0, InvObj(mushroom, 1))

            repeat(2) { grind(player, mushroom, powder) }

            assertEquals(0, player.inv.count(mushroom))
            assertEquals(1, player.inv.count(powder))
        }
    }

    private fun fill(player: Player) {
        for (slot in 0 until INV_SIZE) player.inv.set(slot, InvObj(FILLER, 1))
    }

    @OptIn(InternalApi::class)
    private fun player(): Player = Player().apply {
        client = mockk(relaxed = true)
        uuid = 4242L
        slotId = 1
        assignUid()
        inv = Inventory("inv.inv", INV_SIZE)
        worn = Inventory("inv.worn", 14)
    }

    private fun grind(player: Player, mushroom: String, powder: String) {
        val script = DukeSucellusInstance(mockk(), mockk(), mockk(), mockk(), mockk(), mockk())
        val access = ProtectedAccess(player, GameCoroutine(), ProtectedAccessContextFactory.empty())
        val method = DukeSucellusInstance::class.java.getDeclaredMethod(
            "grind", ProtectedAccess::class.java, String::class.java, String::class.java, String::class.java,
        ).apply { isAccessible = true }
        method.invoke(script, access, mushroom, powder, "You grind the mushroom into dust.")
    }

    companion object {
        private const val INV_SIZE = 28
        private const val FILLER = "obj.pestle_and_mortar"
        private const val ORB = "obj.dt2_awakeners_orb"
        private const val POISON = "obj.duke_sucellus_potion_1_3"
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

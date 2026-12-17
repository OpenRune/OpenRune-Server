package org.rsmod.content.bosses.dukesucellus

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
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
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DukeSucellusInventoryTest {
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
            val script = DukeSucellusInstance(mockk(), deps, mockk(), mockk(), mockk(relaxed = true))
            InstanceScript::class.java.getDeclaredField("manager").apply { isAccessible = true }
                .set(script, manager)
            val access = ProtectedAccess(player, GameCoroutine(), ProtectedAccessContextFactory.empty())
            val required = if (awakened) 3 else 2

            with(script) { access.feed(npc) }
            fill(player)
            player.inv[0] = InvObj(POISON, required + 2)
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

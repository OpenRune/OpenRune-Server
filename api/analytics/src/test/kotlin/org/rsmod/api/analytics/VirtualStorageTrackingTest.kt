package org.rsmod.api.analytics

import io.mockk.mockk
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.VirtualStorageTracking
import org.rsmod.api.inv.storage.mutate
import org.rsmod.api.inv.storage.virtualStorageName
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerVarMutationObserverHolder
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scan.PluginClasspathScan
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("VirtualStorageTracker")
class VirtualStorageTrackingTest {
    @AfterEach
    fun tearDown() {
        VirtualStorageTracker.listener = null
        VirtualStorageTracking.listener = null
        VirtualStorageTracker.forget(1)
        FishBarrelStore.counts = mapOf(383 to 4)
        FishBarrelStore.extra = emptyMap()
    }

    @Test
    fun `store class names become snapshot keys`() {
        assertEquals("fish_barrel_store", virtualStorageName(FishBarrelStore))
        VirtualStorageTracker.register(FishBarrelStore)

        assertEquals(
            mapOf("fish_barrel_store" to mapOf(383 to 4)),
            VirtualStorageTracker.snapshot(player()),
        )
    }

    @Test
    fun `discover picks up object stores without an explicit register call`() {
        VirtualStorageTracker.discover()

        assertEquals(
            mapOf(383 to 4),
            VirtualStorageTracker.snapshot(player())["fish_barrel_store"],
        )
    }

    @Test
    fun `stores are discovered at boot and never need the scan again`() {
        forgetDiscovery()
        PluginClasspathScan.release()
        val context = ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache())
        val script = TrackingScript(mockk(), mockk(), mockk(), mockk())

        with(script) { context.startup() }
        assertTrue(PluginClasspathScan.release())

        assertEquals(
            mapOf(383 to 4),
            VirtualStorageTracker.snapshot(player())["fish_barrel_store"],
        )
        assertFalse(PluginClasspathScan.release())
    }

    @Test
    fun `snapshot diffs report store gains and losses`() {
        val moved = ArrayList<Triple<String, Int, Int>>()
        VirtualStorageTracker.listener =
            VirtualStorageListener { _, store, itemId, delta, _ ->
                moved += Triple(store, itemId, delta)
            }
        VirtualStorageTracker.register(FishBarrelStore)
        val player = player()
        VirtualStorageTracker.capture(player)

        FishBarrelStore.counts = mapOf(383 to 7)
        VirtualStorageTracker.diff(player)
        FishBarrelStore.counts = emptyMap()
        VirtualStorageTracker.diff(player)

        assertEquals(
            listOf(Triple("fish_barrel_store", 383, 3), Triple("fish_barrel_store", 383, -7)),
            moved,
        )
    }

    @Test
    fun `mutate records store changes immediately`() {
        val moved = ArrayList<Triple<String, Int, Int>>()
        VirtualStorageTracker.listener =
            VirtualStorageListener { _, store, itemId, delta, _ ->
                moved += Triple(store, itemId, delta)
            }
        VirtualStorageTracker.register(FishBarrelStore)
        val player = player()
        VirtualStorageTracker.capture(player)

        FishBarrelStore.mutate(player) { FishBarrelStore.counts = mapOf(383 to 6) }
        FishBarrelStore.mutate(player) { FishBarrelStore.counts = mapOf(383 to 4) }
        VirtualStorageTracker.diff(player)

        assertEquals(
            listOf(Triple("fish_barrel_store", 383, 2), Triple("fish_barrel_store", 383, -2)),
            moved,
        )
    }

    @Test
    fun `var writes that skip mutate record on flush`() {
        val moved = ArrayList<Triple<String, Int, Int>>()
        VirtualStorageTracker.listener =
            VirtualStorageListener { _, store, itemId, delta, _ ->
                moved += Triple(store, itemId, delta)
            }
        VirtualStorageTracker.register(FishBarrelStore)
        val player = player()
        VirtualStorageTracker.capture(player)

        FishBarrelStore.counts = mapOf(383 to 6)
        PlayerVarMutationObserverHolder.notify(player)
        VirtualStorageTracker.flushDirty(player)
        VirtualStorageTracker.diff(player)

        assertEquals(listOf(Triple("fish_barrel_store", 383, 2)), moved)
    }

    @Test
    fun `one store diff shares an action id across item changes`() {
        val actionIds = ArrayList<Long>()
        VirtualStorageTracker.listener =
            VirtualStorageListener { _, _, _, _, actionId ->
                actionIds += actionId
            }
        VirtualStorageTracker.register(FishBarrelStore)
        val player = player()
        VirtualStorageTracker.capture(player)

        FishBarrelStore.mutate(player) {
            FishBarrelStore.counts = mapOf(383 to 3)
            FishBarrelStore.extra = mapOf(1511 to 1)
        }

        assertEquals(2, actionIds.size)
        assertEquals(actionIds[0], actionIds[1])
    }

    private fun player(): Player = Player().also { it.characterId = 1 }

    private fun forgetDiscovery() {
        val discovered = VirtualStorageTracking::class.java.getDeclaredField("discovered")
        discovered.isAccessible = true
        discovered.setBoolean(null, false)
    }
}

internal object FishBarrelStore : VirtualStorage {
    var counts: Map<Int, Int> = mapOf(383 to 4)
    var extra: Map<Int, Int> = emptyMap()

    override fun snapshot(player: Player): Map<Int, Int> = counts + extra
}

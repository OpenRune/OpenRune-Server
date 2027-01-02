package org.rsmod.api.analytics

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.virtualStorageName
import org.rsmod.game.entity.Player

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("VirtualStorageTracker")
class VirtualStorageTrackingTest {
    @AfterEach
    fun tearDown() {
        VirtualStorageTracker.listener = null
        VirtualStorageTracker.forget(1)
        FishBarrelStore.counts = mapOf(383 to 4)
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
    fun `snapshot diffs report store gains and losses`() {
        val moved = ArrayList<Triple<String, Int, Int>>()
        VirtualStorageTracker.listener =
            VirtualStorageListener { _, store, itemId, delta ->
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

    private fun player(): Player = Player().also { it.characterId = 1 }
}

internal object FishBarrelStore : VirtualStorage {
    var counts: Map<Int, Int> = mapOf(383 to 4)

    override fun snapshot(player: Player): Map<Int, Int> = counts
}

package org.rsmod.api.analytics

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.inv.storage.VirtualStorageTracking
import org.rsmod.game.entity.Player

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("VirtualStorageTracker")
class VirtualStorageTrackingTest {
    @AfterEach
    fun tearDown() {
        VirtualStorageTracker.listener = null
    }

    @Test
    fun `store mutation methods report through the tracker`() {
        val moved = ArrayList<Triple<String, Int, Int>>()
        VirtualStorageTracker.listener =
            VirtualStorageListener { _, store, itemId, delta ->
                moved += Triple(store, itemId, delta)
            }

        VirtualStorageTracker.moved(Player(), "coal_bag", 453, 12)
        VirtualStorageTracker.moved(Player(), "coal_bag", 453, -4)

        assertEquals(listOf(Triple("coal_bag", 453, 12), Triple("coal_bag", 453, -4)), moved)
    }

    @Test
    fun `hook path suppresses store tracking so PlayerItemStorage can record once`() {
        val moved = ArrayList<Int>()
        VirtualStorageTracker.listener =
            VirtualStorageListener { _, _, _, delta -> moved += delta }

        VirtualStorageTracking.withoutStoreTracking {
            VirtualStorageTracker.moved(Player(), "coal_bag", 453, 5)
        }
        VirtualStorageTracking.moved(Player(), "coal_bag", 453, 5)

        assertEquals(listOf(5), moved)
    }
}

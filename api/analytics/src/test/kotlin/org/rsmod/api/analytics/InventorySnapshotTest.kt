package org.rsmod.api.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InventorySnapshotTest {
    @Test
    fun `encodes compact container maps`() {
        val payload =
            InventorySnapshot.payload(
                10,
                mapOf(
                    "inv.inv" to mapOf(995 to 100, 526 to 1),
                    "inv.bank" to mapOf(995 to 5000),
                    "inv.worn" to emptyMap(),
                ),
            )
        assertTrue(payload.contains("\"characterId\":10"))
        assertTrue(payload.contains("\"inv.inv\":{\"995\":100,\"526\":1}"))
        assertTrue(payload.contains("\"inv.bank\":{\"995\":5000}"))
        assertTrue(!payload.contains("inv.worn"))
    }

    @Test
    fun `virtual stores are included in snapshot containers`() {
        val payload =
            InventorySnapshot.payload(
                10,
                mapOf(
                    "inv.inv" to mapOf(995 to 100),
                    VirtualStorageTracker.containerId("main", 10, "coal_bag") to mapOf(453 to 12),
                ),
            )
        assertTrue(payload.contains("\"virt:main:10:coal_bag\":{\"453\":12}"))
    }

    @Test
    fun `virtual container ids include the world type`() {
        assertEquals(
            "virt:main:10:coal_bag",
            VirtualStorageTracker.containerId("main", 10, "coal_bag"),
        )
        assertEquals(
            "virt:league:10:coal_bag",
            VirtualStorageTracker.containerId("league", 10, "coal_bag"),
        )
    }
}

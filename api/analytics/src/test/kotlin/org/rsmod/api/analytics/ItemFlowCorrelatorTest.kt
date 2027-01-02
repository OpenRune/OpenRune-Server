package org.rsmod.api.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.inv.storage.ItemActionIds

class ItemFlowCorrelatorTest {
    @Test
    fun `pairs bank deposits as transfers`() {
        val correlator = ItemFlowCorrelator()
        correlator.invChange(10, "inv:10:inv.inv", 995, -100, 3200, 3200, 0)
        correlator.invChange(10, "inv:10:inv.bank", 995, 100, 3200, 3200, 0)
        val events = correlator.flush()
        assertEquals(1, events.size)
        assertEquals("ITEM_MOVE", events[0].eventType)
        assertEquals("BANK_DEPOSIT", events[0].movementType)
        assertEquals("inv:10:inv.inv", events[0].sourceContainer)
        assertEquals("inv:10:inv.bank", events[0].destinationContainer)
        assertEquals(100, events[0].quantity)
    }

    @Test
    fun `pairs player drops and pickups with ground containers`() {
        val correlator = ItemFlowCorrelator()
        correlator.groundSpawn(10, "ground:3200:3200:0", 526, 1, 3200, 3200, 0)
        correlator.invChange(10, "inv:10:inv.inv", 526, -1, 3200, 3200, 0)
        val dropped = correlator.flush()
        assertEquals(1, dropped.size)
        assertEquals("GROUND_DROP", dropped[0].movementType)

        correlator.groundRemove(
            "ground:3200:3200:0",
            526,
            1,
            "GROUND_PICKUP",
            3200,
            3200,
            0,
            actorCharacterId = 11,
        )
        correlator.invChange(11, "inv:11:inv.inv", 526, 1, 3200, 3200, 0)
        val picked = correlator.flush()
        assertEquals(1, picked.size)
        assertEquals("GROUND_PICKUP", picked[0].movementType)
        assertEquals("inv:11:inv.inv", picked[0].destinationContainer)
    }

    @Test
    fun `records pickup of a ground item that was never spawned into tracking`() {
        val correlator = ItemFlowCorrelator()
        correlator.groundRemove(
            "ground:3200:3200:0",
            995,
            25,
            "GROUND_PICKUP",
            3200,
            3200,
            0,
            actorCharacterId = 11,
        )
        correlator.invChange(11, "inv:11:inv.inv", 995, 25, 3200, 3200, 0)
        val picked = correlator.flush()
        assertEquals(1, picked.size)
        assertEquals("GROUND_PICKUP", picked[0].movementType)
        assertEquals("ground:3200:3200:0", picked[0].sourceContainer)
        assertEquals("inv:11:inv.inv", picked[0].destinationContainer)
        assertEquals(25, picked[0].quantity)
    }

    @Test
    fun `records trades from offer containers`() {
        val correlator = ItemFlowCorrelator()
        correlator.invChange(20, "inv:main:20:inv.inv", 4151, 1, 1, 1, 0)
        correlator.trade(10, 20, 4151, 1)
        val events = correlator.flush()
        assertEquals(1, events.size)
        assertEquals("TRADE", events[0].movementType)
        assertEquals("inv:main:10:inv.tradeoffer", events[0].sourceContainer)
        assertEquals("inv:main:20:inv.inv", events[0].destinationContainer)
    }

    @Test
    fun `pairs inventory losses with virtual storage gains`() {
        val correlator = ItemFlowCorrelator()
        correlator.invChange(10, "inv:10:inv.inv", 453, -12, 3200, 3200, 0)
        correlator.invChange(10, "virt:10:coal_bag", 453, 12, 3200, 3200, 0)
        val events = correlator.flush()
        assertEquals(1, events.size)
        assertEquals("ITEM_MOVE", events[0].eventType)
        assertEquals("VIRTUAL_DEPOSIT", events[0].movementType)
        assertEquals("inv:10:inv.inv", events[0].sourceContainer)
        assertEquals("virt:10:coal_bag", events[0].destinationContainer)
        assertEquals(12, events[0].quantity)
    }

    @Test
    fun `pairs virtual storage losses with inventory gains`() {
        val correlator = ItemFlowCorrelator()
        correlator.invChange(10, "virt:10:rune_pouch", 556, -50, 1, 1, 0)
        correlator.invChange(10, "inv:10:inv.inv", 556, 50, 1, 1, 0)
        val events = correlator.flush()
        assertEquals(1, events.size)
        assertEquals("ITEM_MOVE", events[0].eventType)
        assertEquals("VIRTUAL_WITHDRAWAL", events[0].movementType)
        assertEquals("virt:10:rune_pouch", events[0].sourceContainer)
        assertEquals("inv:10:inv.inv", events[0].destinationContainer)
    }

    @Test
    fun `treats unmatched gains as creations`() {
        val correlator = ItemFlowCorrelator()
        correlator.invChange(10, "inv:10:inv.inv", 995, 50, 1, 1, 0)
        val events = correlator.flush()
        assertEquals(1, events.size)
        assertEquals("CREATED", events[0].movementType)
        assertTrue(events[0].sourceContainer == null)
    }

    @Test
    fun `does not treat equal quantities of different items as a transform`() {
        val correlator = ItemFlowCorrelator()
        correlator.invChange(10, "inv:10:inv.inv", 1511, -10, 1, 1, 0)
        correlator.invChange(10, "inv:10:inv.inv", 995, 10, 1, 1, 0)
        val events = correlator.flush()
        assertEquals(2, events.size)
        assertTrue(events.any { it.movementType == "DESTROYED" && it.itemId == 1511 })
        assertTrue(events.any { it.movementType == "CREATED" && it.itemId == 995 })
    }

    @Test
    fun `pairs a transform that shares one inventory action`() {
        val correlator = ItemFlowCorrelator()
        correlator.invChange(10, "inv:10:inv.inv", 1511, -10, 1, 1, 0, actionId = 7)
        correlator.invChange(10, "inv:10:inv.inv", 1512, 10, 1, 1, 0, actionId = 7)
        val events = correlator.flush()
        assertEquals(1, events.size)
        assertEquals("ITEM_TRANSFORM", events[0].eventType)
        assertEquals(1511, events[0].inputItemId)
        assertEquals(1512, events[0].itemId)
    }

    @Test
    fun `unrelated actions cannot share a transformation`() {
        val correlator = ItemFlowCorrelator()
        val lossId = ItemActionIds.next()
        val gainId = ItemActionIds.next()
        correlator.invChange(10, "inv:10:inv.inv", 1511, -10, 1, 1, 0, actionId = lossId)
        correlator.invChange(10, "virt:10:coal_bag", 453, 12, 1, 1, 0, actionId = gainId)
        val events = correlator.flush()
        assertEquals(2, events.size)
        assertTrue(events.none { it.eventType == "ITEM_TRANSFORM" })
        assertTrue(events.any { it.movementType == "DESTROYED" && it.itemId == 1511 })
        assertTrue(events.any { it.movementType == "CREATED" && it.itemId == 453 })
    }

    @Test
    fun `does not pair a pickup with another player's gain`() {
        val correlator = ItemFlowCorrelator()
        correlator.groundRemove(
            "ground:3200:3200:0",
            526,
            1,
            "GROUND_PICKUP",
            3200,
            3200,
            0,
            actorCharacterId = 11,
        )
        correlator.invChange(12, "inv:12:inv.inv", 526, 1, 3200, 3200, 0)
        val events = correlator.flush()
        assertEquals(2, events.size)
        assertTrue(events.any { it.movementType == "GROUND_PICKUP" && it.eventType == "GROUND_DESPAWN" })
        assertTrue(events.any { it.movementType == "CREATED" && it.characterId == 12 })
    }
}

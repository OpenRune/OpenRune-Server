@file:OptIn(UncheckedType::class)

package org.rsmod.content.bosses.chaosfanatic

import dev.openrune.types.InventoryServerType
import dev.openrune.types.util.UncheckedType
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.random.SequenceRandom
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.api.invtx.set

class ChaosFanaticDisarmTest {

    @Test
    fun `right hand weapon is unequipped first`() {
        val worn = inventory(WORN_SIZE)
        worn.set(Wearpos.Hat.slot, InvObj(1, 1))
        worn.set(Wearpos.RightHand.slot, InvObj(2, 1))

        assertEquals(
            Wearpos.RightHand.slot,
            disarmSlot(worn, inventory(INV_SIZE), SequenceRandom()),
        )
    }

    @Test
    fun `random worn slot is picked without a weapon`() {
        val worn = inventory(WORN_SIZE)
        worn.set(Wearpos.Hat.slot, InvObj(1, 1))
        worn.set(Wearpos.Torso.slot, InvObj(2, 1))

        val random = SequenceRandom().apply { next = 1 }

        assertEquals(Wearpos.Torso.slot, disarmSlot(worn, inventory(INV_SIZE), random))
    }

    @Test
    fun `full inventory negates the disarm even when the weapon would stack`() {
        val worn = inventory(WORN_SIZE)
        worn.set(Wearpos.RightHand.slot, InvObj(1, 50))
        val inv = inventory(INV_SIZE)
        for (slot in 0 until INV_SIZE) {
            inv.set(slot, InvObj(1, 1))
        }

        assertNull(disarmSlot(worn, inv, SequenceRandom()))
    }

    @Test
    fun `one free slot allows the disarm`() {
        val worn = inventory(WORN_SIZE)
        worn.set(Wearpos.RightHand.slot, InvObj(1, 1))
        val inv = inventory(INV_SIZE)
        for (slot in 0 until INV_SIZE - 1) {
            inv.set(slot, InvObj(2, 1))
        }

        assertEquals(Wearpos.RightHand.slot, disarmSlot(worn, inv, SequenceRandom()))
    }

    @Test
    fun `empty equipment unequips nothing`() {
        assertNull(disarmSlot(inventory(WORN_SIZE), inventory(INV_SIZE), SequenceRandom()))
    }

    @Test
    fun `client only slots are ignored`() {
        val worn = inventory(WORN_SIZE)
        worn.set(Wearpos.Arms.slot, InvObj(1, 1))
        worn.set(Wearpos.Hair.slot, InvObj(2, 1))
        worn.set(Wearpos.Jaw.slot, InvObj(3, 1))

        assertNull(disarmSlot(worn, inventory(INV_SIZE), SequenceRandom()))
    }

    private fun inventory(size: Int): Inventory =
        Inventory(InventoryServerType(size = size, flags = 0), arrayOfNulls(size))

    private companion object {
        private const val WORN_SIZE = 14
        private const val INV_SIZE = 28
    }
}

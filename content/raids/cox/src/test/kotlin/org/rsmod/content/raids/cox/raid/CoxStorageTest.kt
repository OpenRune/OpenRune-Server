package org.rsmod.content.raids.cox.raid

import dev.openrune.types.InventoryServerType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@OptIn(UncheckedType::class)
class CoxStorageTest {
    private fun store(size: Int = 120, vararg objs: InvObj): Inventory {
        val inv = Inventory(InventoryServerType(size = size, flags = 0), arrayOfNulls(size))
        objs.forEachIndexed { slot, obj -> inv[slot] = obj }
        return inv
    }

    @Test
    fun `unstackable items take one slot each up to the tier's space`() {
        val inv = store(120, InvObj(SHARK, 1), InvObj(SHARK, 1))
        assertEquals(23, CoxStorage.room(inv, 25, SHARK, stackable = false, count = 28))
        assertEquals(5, CoxStorage.room(inv, 25, SHARK, stackable = false, count = 5))
    }

    @Test
    fun `a full private storage takes nothing more`() {
        val inv = store(30, *Array(25) { InvObj(SHARK, 1) })
        assertEquals(0, CoxStorage.room(inv, 25, SHARK, stackable = false, count = 1))
        assertEquals(0, CoxStorage.room(inv, 25, COINS, stackable = true, count = 10))
    }

    @Test
    fun `space never goes past the store's own size`() {
        val inv = store(10, *Array(10) { InvObj(SHARK, 1) })
        assertEquals(0, CoxStorage.room(inv, 1500, SHARK, stackable = false, count = 3))
    }

    @Test
    fun `a stackable joins its stack even when the storage is full`() {
        val inv = store(25, *Array(25) { if (it == 0) InvObj(COINS, 100) else InvObj(SHARK, 1) })
        assertEquals(50, CoxStorage.room(inv, 25, COINS, stackable = true, count = 50))
    }

    @Test
    fun `a stack never overflows past the most one stack holds`() {
        val inv = store(25, InvObj(COINS, Int.MAX_VALUE - 10))
        assertEquals(10, CoxStorage.room(inv, 25, COINS, stackable = true, count = 1000))
        val full = store(25, InvObj(COINS, Int.MAX_VALUE))
        assertEquals(0, CoxStorage.room(full, 25, COINS, stackable = true, count = 1))
    }

    @Test
    fun `nothing asked for takes no room`() {
        assertEquals(0, CoxStorage.room(store(), 25, SHARK, stackable = false, count = 0))
        assertEquals(0, CoxStorage.room(store(), 25, COINS, stackable = true, count = -5))
    }

    @Test
    fun `leaving clears raid items only and keeps every other item`() {
        val inv = store(120, InvObj(KINDLING, 5), InvObj(SHARK, 1), InvObj(KINDLING, 3), InvObj(COINS, 77))
        assertEquals(2, CoxStorage.clearRaidItems(inv, setOf(KINDLING)))
        assertEquals(0, inv.count { it?.id == KINDLING })
        assertEquals(1, inv.count { it?.id == SHARK })
        assertEquals(77, inv.sumOf { if (it?.id == COINS) it.count else 0 })
    }

    private companion object {
        const val SHARK = 385
        const val COINS = 995
        const val KINDLING = 20799
    }
}

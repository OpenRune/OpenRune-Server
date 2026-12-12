@file:OptIn(UncheckedType::class)

package org.rsmod.api.shops.restock

import dev.openrune.types.InvStock
import dev.openrune.types.InventoryServerType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

class ShopOverstockDecayTest {
    private val stock = 500
    private val type =
        InventoryServerType(
            size = 1,
            stock = listOf(InvStock(obj = 1, count = stock, restockCycles = 100)),
            overstockThreshold = 200,
            overstockPercent = 1,
        )

    private fun restock(count: Int): Int {
        val inv = Inventory(type, arrayOf(InvObj(1, count)))
        val process = ShopRestockProcess(MapClock(100))
        process += inv
        process.process()
        return inv.objs[0]!!.count
    }

    @Test
    fun `decay starts strictly above the threshold and rounds down to whole objs`() {
        for ((excess, remaining) in listOf(200 to 199, 201 to 199, 299 to 297, 300 to 297)) {
            assertEquals(stock + remaining, restock(stock + excess))
        }
    }

    @Test
    fun `decay cannot overflow at maximum stock and deficits restore one obj`() {
        assertEquals(2_126_008_816, restock(Int.MAX_VALUE))
        assertEquals(stock, restock(stock - 1))
    }

    @Test
    fun `shops without decay metadata still lose one obj per restock tick`() {
        val plain = Inventory(type.copy(overstockThreshold = 0, overstockPercent = 0), arrayOf(InvObj(1, stock + 1000)))
        val process = ShopRestockProcess(MapClock(100))
        process += plain
        process.process()
        assertEquals(stock + 999, plain.objs[0]!!.count)
    }
}

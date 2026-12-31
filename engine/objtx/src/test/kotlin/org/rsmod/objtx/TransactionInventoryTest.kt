package org.rsmod.objtx

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TransactionInventoryTest {
    @Test
    fun `searching one inventory keeps the slots found in another`() {
        val obj = TransactionObj(id = 1)
        val first = inventory(null, obj)
        val second = inventory(obj, null)

        val slots = first.indexesOf(obj.id, max = 1)
        second.indexesOf(obj.id, max = 1)

        assertEquals(listOf(1), slots)
    }

    private fun inventory(vararg objs: TransactionObj?): TransactionInventory<TransactionObj> =
        TransactionInventory(
            TransactionInventory.NormalStack,
            output = arrayOf(*objs),
            image = arrayOf(*objs),
        )
}

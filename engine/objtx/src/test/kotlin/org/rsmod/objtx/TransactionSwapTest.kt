package org.rsmod.objtx

import java.util.BitSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class TransactionSwapTest {
    @ParameterizedTest
    @ValueSource(ints = [10, Int.MAX_VALUE])
    fun `swapping a stack onto itself leaves the inventory unchanged`(count: Int) {
        val stack = TransactionObj(id = 1, count = count)
        val slots = arrayOf<TransactionObj?>(stack)
        val modifiedSlots = BitSet()
        val transaction = Transaction<TransactionObj>(input = { it }, output = { it })
        transaction.stackableLookup = setOf(stack.id)
        val inventory =
            transaction.register(
                TransactionInventory(
                    TransactionInventory.NormalStack,
                    output = slots,
                    image = slots.copyOf(),
                    modifiedSlots = modifiedSlots,
                )
            )

        transaction.swap {
            from = inventory
            into = inventory
            fromSlot = 0
            intoSlot = 0
            merge = true
        }
        transaction.results().commitAll()

        assertEquals(stack, slots.single())
        assertTrue(modifiedSlots.isEmpty)
    }
}

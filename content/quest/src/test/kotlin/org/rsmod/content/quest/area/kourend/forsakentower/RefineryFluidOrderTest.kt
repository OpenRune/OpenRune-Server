package org.rsmod.content.quest.area.kourend.forsakentower

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RefineryFluidOrderTest {
    @Test
    fun `every number puts the five fluids in a different order`() {
        val orders = (0 until 120).map(Refinery::fluidOrder)

        assertEquals(120, orders.toSet().size)
        for (place in 0 until 5) {
            assertEquals(24, orders.count { it[place] == "Cleansing fluid" }, "place $place")
        }
    }
}

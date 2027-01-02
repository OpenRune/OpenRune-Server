@file:OptIn(UncheckedType::class)

package org.rsmod.api.death

import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.inv.InvObj

class DeathLossTrackerTest {
    @Test
    fun `stored items keep the quantity that did not drop`() {
        val lost = listOf(InvObj(995, 25), InvObj(526, 1))
        val dropped = listOf(InvObj(995, 10))
        assertEquals(listOf(InvObj(995, 15), InvObj(526, 1)), DeathLossTracker.stored(lost, dropped))
    }
}

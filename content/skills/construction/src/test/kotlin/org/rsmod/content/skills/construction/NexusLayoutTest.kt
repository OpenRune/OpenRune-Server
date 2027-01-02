package org.rsmod.content.skills.construction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class NexusLayoutTest {
    @Test
    fun `a teleport takes the first free slot the tier offers`() {
        val layout = layout(VARROCK, 0, FALADOR, 0)

        assertEquals(listOf(VARROCK, CAMELOT, FALADOR, 0), layout.add(CAMELOT, 4)?.slots)
        assertNull(layout.add(CAMELOT, capacity = 1))
        assertNull(layout.add(FALADOR, capacity = 4))
        assertNull(layout(VARROCK, CAMELOT, FALADOR, LUMBRIDGE).add(ARDOUGNE, capacity = 4))
    }

    @Test
    fun `only teleports that were not saved before are charged for`() {
        val saved = layout(VARROCK, FALADOR, 0, 0)

        assertEquals(listOf(CAMELOT), saved.add(CAMELOT, 4)?.addedTo(saved))
        assertEquals(emptyList<Int>(), saved.swap(0, 1)?.addedTo(saved))
        assertEquals(emptyList<Int>(), saved.remove(VARROCK).addedTo(saved))
        assertEquals(emptyList<Int>(), saved.remove(VARROCK).add(VARROCK, 4)?.addedTo(saved))
    }

    @Test
    fun `removing a teleport also takes it off the left click`() {
        val slots = listOf(VARROCK, FALADOR)
        val alternate = PohNexus.alternateId(VARROCK)

        assertEquals(0, NexusLayout(slots, VARROCK).remove(VARROCK).leftClick)
        assertEquals(0, NexusLayout(slots, alternate).remove(VARROCK).leftClick)
        assertEquals(alternate, NexusLayout(slots, alternate).remove(FALADOR).leftClick)
    }

    private fun layout(vararg slots: Int) = NexusLayout(slots.toList(), leftClick = 0)

    private companion object {
        const val VARROCK = 1
        const val LUMBRIDGE = 2
        const val FALADOR = 3
        const val CAMELOT = 4
        const val ARDOUGNE = 5
    }
}

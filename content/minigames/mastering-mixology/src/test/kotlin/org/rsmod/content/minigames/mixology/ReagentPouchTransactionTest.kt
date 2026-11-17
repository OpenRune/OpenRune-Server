package org.rsmod.content.minigames.mixology

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ReagentPouchTransactionTest : MixologyTransactionTestBase() {
    private fun playerWithPouch(): Player =
        newPlayer().apply { invMap[ReagentPouch.INV] = inventory(ReagentPouch.INV, 32) }

    private fun Player.total(obj: String): Int = inv.count(obj) + reagentPouch().count(obj)

    @Test
    fun `fill moves secondaries into the pouch without losing any`() {
        val player = playerWithPouch()
        player.inv[0] = InvObj(NEWT, 1)
        player.inv[1] = InvObj(NEWT, 1)
        player.inv[2] = InvObj(SNAPE, 1)
        assertTrue(player.fillReagentPouch())
        assertEquals(0, player.inv.count(NEWT))
        assertEquals(2, player.reagentPouch().count(NEWT))
        assertEquals(1, player.reagentPouch().count(SNAPE))
    }

    @Test
    fun `fill stops at the capacity and keeps the rest in the inventory`() {
        val player = playerWithPouch()
        for (slot in 0 until 28) player.inv[slot] = InvObj(NEWT, 1)
        assertTrue(player.fillReagentPouch())
        assertEquals(ReagentPouch.CAPACITY, player.reagentPouch().count(NEWT))
        assertEquals(28 - ReagentPouch.CAPACITY, player.inv.count(NEWT))
        assertFalse(player.fillReagentPouch())
        assertEquals(28, player.total(NEWT))
    }

    @Test
    fun `fill ignores items that are not storable`() {
        val player = playerWithPouch()
        player.inv[0] = InvObj("obj.spade", 1)
        assertFalse(player.fillReagentPouch())
        assertEquals(1, player.inv.count("obj.spade"))
    }

    @Test
    fun `empty returns everything and leaves the pouch empty`() {
        val player = playerWithPouch()
        player.inv[0] = InvObj(NEWT, 1)
        player.inv[1] = InvObj(SNAPE, 1)
        player.fillReagentPouch()
        assertTrue(player.emptyReagentPouchInto(player.inv))
        assertEquals(1, player.inv.count(NEWT))
        assertEquals(1, player.inv.count(SNAPE))
        assertEquals(0, player.reagentPouch().count(NEWT))
        assertEquals(0, player.reagentPouch().count(SNAPE))
    }

    @Test
    fun `empty with no room rolls the failing item back and loses nothing`() {
        val player = playerWithPouch()
        player.inv[0] = InvObj(NEWT, 1)
        player.fillReagentPouch()
        player.fillWith("obj.spade")
        assertFalse(player.emptyReagentPouchInto(player.inv))
        assertEquals(1, player.reagentPouch().count(NEWT))
        assertEquals(0, player.inv.count(NEWT))
        assertEquals(28, player.inv.count("obj.spade"))
    }

    private companion object {
        const val NEWT = "obj.eye_of_newt"
        const val SNAPE = "obj.snape_grass"
    }
}

package org.rsmod.content.minigames.mixology

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.invtx.invTransfer
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DigweedBankTransactionTest : MixologyTransactionTestBase() {
    private fun base(): InvObj = InvObj(checkNotNull(MixologyPotions.unfinishedOfIndex(POTION)), 1)

    private fun banker(): Player =
        newPlayer().apply { invMap["inv.bank"] = inventory("inv.bank", 800) }

    private fun Player.bank() = invMap.getOrPut("inv.bank")

    private fun Player.deposit(slot: Int) {
        assertTrue(invTransfer(inv, slot, 1, bank()).success)
    }

    @Test
    fun `plain and digweed bases keep separate bank slots and their vars`() {
        val player = banker()
        val digweed = MixologyPotions.withDigweed(base(), true)
        player.inv.set(0, digweed)
        player.inv.set(1, base())
        player.inv.set(2, base())

        player.deposit(0)
        player.deposit(1)
        player.deposit(2)

        val banked = player.bank().objs.filterNotNull()
        assertEquals(3, banked.size)
        assertTrue(banked.all { it.count == 1 && it.id == digweed.id })
        assertEquals(1, banked.count { MixologyPotions.hasDigweed(it) })
        assertTrue(player.inv.objs.all { it == null })

        for (slot in player.bank().objs.indices.reversed()) {
            if (player.bank()[slot] == null) continue
            assertTrue(player.invTransfer(player.bank(), slot, 1, player.inv).success)
        }

        val withdrawn = player.inv.objs.filterNotNull()
        assertEquals(3, withdrawn.size)
        assertEquals(1, withdrawn.count { MixologyPotions.hasDigweed(it) })
        assertFalse(player.bank().objs.any { it != null })
    }

    @Test
    fun `withdrawing several plain bases at once moves each individually`() {
        val player = banker()
        repeat(3) { player.inv.set(it, base())}
        repeat(3) { player.deposit(it) }

        val first = player.bank().objs.indexOfFirst { it != null }
        assertTrue(player.invTransfer(player.bank(), first, 3, player.inv).success)

        assertEquals(3, player.inv.objs.count { it?.id == base().id && it.count == 1 })
        assertFalse(player.bank().objs.any { it != null })
    }

    private companion object {
        const val POTION = 4
    }
}

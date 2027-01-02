package org.rsmod.content.skills.magic.runepouch

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.invtx.set
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class DivineRunePouchScriptTest {
    @Test
    fun GameTestState.`weaving and reverting never lose or copy the thread`() =
        runInjectedGameTest(DivineRunePouchScript::class, null, DivineRunePouchScript::class) {
            script ->
            player.clearInv()
            player.inv.set(0, InvObj(THREAD))
            player.inv.set(4, InvObj(POUCH))
            for (slot in 0..3) RunePouch.setSlot(player, slot, RUNES[slot], 100)

            with(script) {
                player.withProtectedAccess {
                    assertTrue(weaveIn(threadSlot = 0, pouchSlot = 4))
                    assertFalse(weaveIn(threadSlot = 0, pouchSlot = 4))
                }
            }
            assertEquals(InvObj(DIVINE), player.inv[4])
            assertEquals(1, player.inv.count { it != null })

            with(script) {
                player.withProtectedAccess {
                    assertTrue(pullOut(4))
                    assertFalse(pullOut(4))
                }
            }
            assertEquals(InvObj(POUCH), player.inv[4])
            assertEquals(1, player.inv.count(THREAD))
            assertEquals(2, player.inv.count { it != null })
            for (slot in 0..2) assertEquals(RUNES[slot] to 100, RunePouch.slot(player, slot))
            assertNull(RunePouch.slot(player, 3))
        }

    @Test
    fun GameTestState.`a full inventory keeps the divine pouch and its fourth rune`() =
        runInjectedGameTest(DivineRunePouchScript::class, null, DivineRunePouchScript::class) {
            script ->
            player.clearInv()
            for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bronze_dagger"))
            player.inv.set(0, InvObj(DIVINE))
            RunePouch.setSlot(player, 3, RUNES[3], 100)

            with(script) { player.withProtectedAccess { assertFalse(pullOut(0)) } }

            assertEquals(InvObj(DIVINE), player.inv[0])
            assertEquals(0, player.inv.count(POUCH))
            assertEquals(RUNES[3] to 100, RunePouch.slot(player, 3))
        }

    private companion object {
        const val THREAD = "obj.thread_of_elidinis"
        const val POUCH = "obj.bh_rune_pouch"
        const val DIVINE = "obj.divine_rune_pouch"
        val RUNES = listOf("obj.airrune", "obj.waterrune", "obj.earthrune", "obj.firerune")
    }
}

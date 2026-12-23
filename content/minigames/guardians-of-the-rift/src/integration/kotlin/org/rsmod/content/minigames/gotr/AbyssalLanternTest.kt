package org.rsmod.content.minigames.gotr

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.runecrafting.items.AbyssalLanternEvents
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class AbyssalLanternTest {
    @Test
    fun GameTestState.`lighting takes six logs once and putting it out returns none`() =
        runGameTest(AbyssalLanternEvents::class) {
            carry(logs = 7)
            light()
            light()
            assertHeld(logs = 7, unlit = 1, lit = 0)
            advance(3)
            assertHeld(logs = 1, unlit = 0, lit = 1)
            assertEquals(InvObj(LIT), player.inv[0])

            player.withProtectedAccess {
                publish(HeldObjEvents.Op3(0, InvObj(LIT), item(LIT), player.inv))
            }
            assertHeld(logs = 1, unlit = 1, lit = 0)
        }

    @Test
    fun GameTestState.`nothing is taken when the lantern cannot be lit`() =
        runGameTest(AbyssalLanternEvents::class) {
            carry(logs = 5)
            light()
            advance(3)
            assertHeld(logs = 5, unlit = 1, lit = 0)

            carry(logs = 6)
            light()
            player.inv[3] = null
            advance(3)
            assertHeld(logs = 5, unlit = 1, lit = 0)

            carry(logs = 6)
            player.inv[20] = InvObj(LIT)
            light()
            advance(3)
            assertHeld(logs = 6, unlit = 1, lit = 1)

            carry(logs = 6)
            player.setBaseLevel("stat.firemaking", 59)
            light()
            advance(3)
            assertHeld(logs = 6, unlit = 1, lit = 0)
        }

    private fun GameTestScope.carry(logs: Int) {
        player.clearInv()
        player.setBaseLevel("stat.firemaking", 60)
        player.inv[0] = InvObj(UNLIT)
        player.inv[1] = InvObj("obj.tinderbox")
        for (slot in 2 until 2 + logs) player.inv[slot] = InvObj(LOGS)
    }

    private fun GameTestScope.light() {
        player.withProtectedAccess { publish(HeldUEvents.Type(item(LOGS), 2, item(UNLIT), 0)) }
    }

    private fun GameTestScope.assertHeld(logs: Int, unlit: Int, lit: Int) {
        val held = listOf(LOGS, UNLIT, LIT).map { player.inv.count(it) }
        assertEquals(listOf(logs, unlit, lit), held)
    }

    private fun item(obj: String): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ)))

    private companion object {
        const val UNLIT = "obj.abyssal_lantern"
        const val LIT = "obj.abyssal_lantern_yew"
        const val LOGS = "obj.yew_logs"
    }
}

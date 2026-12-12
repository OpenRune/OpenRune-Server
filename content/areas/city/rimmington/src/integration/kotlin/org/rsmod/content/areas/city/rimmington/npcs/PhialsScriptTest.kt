package org.rsmod.content.areas.city.rimmington.npcs

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.NpcUDefaultEvents
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class PhialsScriptTest {
    @Test
    fun GameTestState.`full pack does not charge when neither stack is consumed`() =
        runGameTest(PhialsScript::class) {
            prepareInventory(coins = 10, notes = 2)
            val before = player.inv.objs.toList()
            useNotes()
            choose(1)
            assertEquals(before, player.inv.objs.toList())
            assertFalse(player.ui.containsModal("interface.objectbox"))
        }

    @Test
    fun GameTestState.`consuming the note stack frees the output slot`() =
        runGameTest(PhialsScript::class) {
            prepareInventory(coins = 11, notes = 1)
            useNotes()
            choose(1)
            assertExchange(coins = 6, notes = 0, items = 1)
            assertTrue(player.ui.containsModal("interface.objectbox"))
        }

    @Test
    fun GameTestState.`exact payment frees the output slot`() =
        runGameTest(PhialsScript::class) {
            prepareInventory(coins = 5, notes = 2)
            useNotes()
            choose(1)
            assertExchange(coins = 0, notes = 1, items = 1)
        }

    @Test
    fun GameTestState.`all can consume both stacks in a full pack`() =
        runGameTest(PhialsScript::class) {
            prepareInventory(coins = 10, notes = 2)
            useNotes()
            choose(3)
            assertExchange(coins = 0, notes = 0, items = 2)
        }

    @Test
    fun GameTestState.`all and x limit by coins and actual output space`() {
        for (option in listOf(3, 4)) {
            for ((coins, freeSlots, exchanged) in listOf(Triple(10, 1, 2), Triple(100, 1, 1), Triple(100, 5, 5))) {
                runGameTest(PhialsScript::class) {
                    prepareInventory(coins, notes = 10, freeSlots)
                    useNotes()
                    choose(option)
                    if (option == 4) player.activeCoroutine!!.resumeWith(ResumePCountDialogInput(100))
                    assertExchange(coins - exchanged * 5, notes = 10 - exchanged, items = exchanged, fillers = 26 - freeSlots)
                }
            }
        }
    }

    @Test
    fun GameTestState.`missing or replaced inputs during x leave remaining inventory intact`() {
        for (slot in listOf(0, 1)) {
            for (replace in listOf(false, true)) {
                runGameTest(PhialsScript::class) {
                    prepareInventory(coins = 10, notes = 2, freeSlots = 2)
                    useNotes()
                    choose(4)
                    player.inv[slot] = if (replace) InvObj("obj.kebab", 1) else null
                    val before = player.inv.objs.toList()
                    player.activeCoroutine!!.resumeWith(ResumePCountDialogInput(2))
                    assertEquals(before, player.inv.objs.toList())
                    assertFalse(player.ui.containsModal("interface.objectbox"))
                }
            }
        }
    }

    @Test
    fun GameTestState.`cancel preserves notes and payment`() =
        runGameTest(PhialsScript::class) {
            prepareInventory(coins = Int.MAX_VALUE, notes = 3, freeSlots = 3)
            val before = player.inv.objs.toList()
            useNotes()
            choose(5)
            assertEquals(before, player.inv.objs.toList())
        }

    private fun GameTestScope.prepareInventory(coins: Int, notes: Int, freeSlots: Int = 0) {
        player.activeCoroutine?.cancel()
        advance()
        player.clearInv()
        player.fillInv(InvObj("obj.kebab", 1))
        val item = checkNotNull(ServerCacheManager.getItem("obj.plank_oak".asRSCM(RSCMType.OBJ)))
        player.inv[0] = InvObj("obj.coins", coins)
        player.inv[1] = InvObj(checkNotNull(ServerCacheManager.getItem(item.certlink)), notes)
        for (slot in 28 - freeSlots until 28) player.inv[slot] = null
    }

    private fun GameTestScope.useNotes() {
        val npc = Npc("npc.uncerter_rimmington", player.coords.translateZ(1))
        val note = checkNotNull(ServerCacheManager.getItem(player.inv[1]!!.id))
        player.withProtectedAccess {
            check(eventBus.publish(this, NpcUDefaultEvents.OpType(npc, 1, note, npc.visType)))
        }
    }

    private fun GameTestScope.assertExchange(coins: Int, notes: Int, items: Int, fillers: Int = 26) {
        val item = checkNotNull(ServerCacheManager.getItem("obj.plank_oak".asRSCM(RSCMType.OBJ)))
        assertEquals(coins, player.inv.count("obj.coins"))
        assertEquals(notes, player.inv.count(checkNotNull(ServerCacheManager.getItem(item.certlink)).internalName))
        assertEquals(items, player.inv.count("obj.plank_oak"))
        assertEquals(fillers, player.inv.count("obj.kebab"))
    }

    private fun GameTestScope.choose(option: Int) = resume("component.chatmenu:options", option)

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        player.activeCoroutine!!.resumeWith(ResumePauseButtonInput(component, sub))
    }
}

package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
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
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class OddOldManScriptTest {
    @Test
    fun GameTestState.`first exchange plays the intro and gives thirty noted big bones`() {
        runGameTest(OddOldManScript::class) {
            player.clearInv()
            player.setVarp(INTRO_SEEN, 0)
            player.inv[0] = InvObj(UNCHARGED)
            useAmulet(0)
            finishDialogue(selections = listOf(1))
            assertEquals(0, player.inv.count(UNCHARGED))
            assertEquals(30, player.inv.count(NOTED_BIG_BONES))
            assertEquals(1, player.vars[INTRO_SEEN])
        }
    }

    @Test
    fun GameTestState.`subsequent single exchange declines without touching the amulet`() {
        runGameTest(OddOldManScript::class) {
            player.clearInv()
            player.setVarp(INTRO_SEEN, 1)
            player.inv[0] = InvObj(UNCHARGED)
            useAmulet(0)
            finishDialogue(selections = listOf(2))
            assertEquals(InvObj(UNCHARGED), player.inv[0])
            assertEquals(0, player.inv.count(NOTED_BIG_BONES))
        }
    }

    @Test
    fun GameTestState.`multiple amulets exchange through the count dialog`() {
        runGameTest(OddOldManScript::class) {
            player.clearInv()
            player.setVarp(INTRO_SEEN, 1)
            player.inv[0] = InvObj(UNCHARGED)
            player.inv[1] = InvObj(UNCHARGED)
            useAmulet(0)
            finishDialogue(count = 2)
            assertEquals(0, player.inv.count(UNCHARGED))
            assertEquals(60, player.inv.count(NOTED_BIG_BONES))
            assertEquals(1, player.inv.objs.count { it?.id == itemType(NOTED_BIG_BONES).id })
        }
    }

    private fun GameTestScope.useAmulet(slot: Int) {
        val npc = Npc(ODD_OLD_MAN, CoordGrid(3361, 3505, 0))
        val obj = checkNotNull(player.inv[slot])
        val objType = checkNotNull(ServerCacheManager.getItem(obj.id))
        player.withProtectedAccess {
            check(eventBus.publish(this, NpcUDefaultEvents.OpType(npc, slot, objType, npc.visType)))
        }
    }

    private fun GameTestScope.finishDialogue(
        selections: List<Int> = emptyList(),
        count: Int? = null,
    ) {
        val options = selections.iterator()
        repeat(100) {
            val coroutine = player.activeCoroutine ?: return
            if (coroutine.isIdle) {
                return
            }
            when {
                coroutine.isAwaiting(ResumePCountDialogInput::class) -> {
                    coroutine.resumeWith(ResumePCountDialogInput(checkNotNull(count)))
                }
                coroutine.isAwaiting(ResumePauseButtonInput::class) -> {
                    val input =
                        when {
                            player.ui.containsModal("interface.chatmenu") ->
                                ResumePauseButtonInput(
                                    "component.chatmenu:options",
                                    options.next(),
                                )
                            player.ui.containsModal("interface.objectbox") ->
                                ResumePauseButtonInput("component.objectbox:universe", -1)
                            player.ui.containsModal("interface.chat_left") ->
                                ResumePauseButtonInput("component.chat_left:continue", -1)
                            player.ui.containsModal("interface.chat_right") ->
                                ResumePauseButtonInput("component.chat_right:continue", -1)
                            player.ui.containsModal("interface.messagebox") ->
                                ResumePauseButtonInput("component.messagebox:continue", -1)
                            else -> return
                        }
                    coroutine.resumeWith(input)
                }
                else -> return
            }
        }
        error("Dialogue did not finish.")
    }

    private fun itemType(name: String) =
        checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private companion object {
        const val ODD_OLD_MAN = "npc.rag_odd_old_man_vis"
        const val UNCHARGED = "obj.giantsoul_amulet_uncharged"
        const val NOTED_BIG_BONES = "obj.cert_big_bones"
        const val INTRO_SEEN = "varp.royal_titans_giantsoul_intro"
    }
}

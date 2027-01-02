package org.rsmod.content.quest.area.kourend

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kourend.queenofthieves.Warrens
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.inv.InvObj
import org.rsmod.game.ui.UserInterface
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class QueenOfThievesTest {
    @Test
    fun GameTestState.`the coins are paid once, also when the page had to wait for room`() =
        runGameTest(Warrens::class) {
            player.placeAt(TENT)
            player.clearAllInvs()
            player.setVarBit(STAGE, 12)
            player.setVarBit("varbit.piscquest_queen_vis", 1)
            for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bucket_empty"))
            player.inv.set(0, null)

            talkToQueen()
            assertEquals(13, player.vars[STAGE])
            assertEquals(2000, player.inv.count(COINS))
            assertEquals(0, player.inv.count(PAGE))

            player.inv.set(1, null)
            repeat(3) { talkToQueen() }
            assertEquals(2000, player.inv.count(COINS))
            assertEquals(1, player.inv.count(PAGE))
        }

    @Test
    fun GameTestState.`assumed completions open the tent, but not for a player on the quest`() =
        runGameTest(Warrens::class) {
            val previous = QuestRequirements.activePolicy()
            try {
                QuestRequirements.install(
                    QuestRequirementPolicy(QuestRequirementMode.AssumeCompleted)
                )
                allocZoneCollision(TENT)
                for ((stage, inside, next) in
                    listOf(Triple(0, true, 0), Triple(6, false, 6), Triple(7, true, 8))) {
                    player.setVarBit(STAGE, stage)
                    player.placeAt(DOORWAY)
                    goThroughDoorway()
                    assertEquals(inside, player.coords.z > DOORWAY.z, "stage $stage")
                    assertEquals(next, player.vars[STAGE])
                }
            } finally {
                QuestRequirements.install(previous)
            }
        }

    private fun GameTestScope.talkToQueen() {
        player.ifClose()
        val type = checkNotNull(ServerCacheManager.getNpc(QUEEN.asRSCM(RSCMType.NPC)))
        val queen = spawnNpc(TENT.translateX(1), type)
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(queen))) }
        advance()
        finishConversation()
    }

    private fun GameTestScope.goThroughDoorway() {
        val doorway = placeMapLoc(DOORWAY, "loc.piscquest_tentdoor")
        val type = checkNotNull(ServerCacheManager.getObject(doorway.id))
        player.withProtectedAccess {
            check(eventBus.publish(this, LocEvents.Op1(doorway, doorway, type)))
        }
        advance()
        finishConversation()
        advance(ticks = 3)
    }

    private fun GameTestScope.finishConversation() {
        repeat(30) {
            val (chat, button) = CHATS.firstOrNull { player.ui.containsModal(it.first) } ?: return
            val goodbye = if (chat == "interface.chatmenu") 5 else -1
            val modal = UserInterface(chat.asRSCM(RSCMType.INTERFACE))
            player.ui.queueClose(checkNotNull(player.ui.modals.getComponent(modal)))
            player.resumeActiveCoroutine(ResumePauseButtonInput(button, goodbye))
            advance()
        }
        error("The conversation does not end.")
    }

    private companion object {
        val DOORWAY = CoordGrid(1765, 10149)
        val TENT = CoordGrid(1764, 10157)
        val CHATS =
            listOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.chatmenu" to "component.chatmenu:options",
            )
        const val STAGE = "varbit.piscquest"
        const val QUEEN = "npc.piscquest_queen"
        const val PAGE = "obj.veos_memoirs_pisc_page"
        const val COINS = "obj.coins"
    }
}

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
import org.rsmod.content.quest.area.kourend.depthsofdespair.CrabclawCaves
import org.rsmod.content.quest.area.kourend.depthsofdespair.HosidiusHousehold
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.inv.InvObj
import org.rsmod.game.ui.UserInterface
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class DepthsOfDespairTest {
    @Test
    fun GameTestState.`the coins are paid once, also when there was no room for them at first`() =
        runGameTest(HosidiusHousehold::class) {
            player.placeAt(HOUSE)
            player.clearAllInvs()
            player.setVarBit(STAGE, 10)
            for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bucket_empty"))
            player.inv.set(3, InvObj(ACCORD))

            talkToLord()
            assertEquals(11, player.vars[STAGE])
            assertEquals(0, player.inv.count(ACCORD))
            assertEquals(1, player.inv.count(PAGE))
            assertEquals(0, player.inv.count(COINS))

            player.inv.set(0, null)
            repeat(3) { talkToLord() }
            assertEquals(4000, player.inv.count(COINS))
            assertEquals(1, player.inv.count(PAGE))
        }

    @Test
    fun GameTestState.`assumed completions open the caves, but not for a player on the quest`() =
        runGameTest(CrabclawCaves::class) {
            val previous = QuestRequirements.activePolicy()
            try {
                QuestRequirements.install(
                    QuestRequirementPolicy(QuestRequirementMode.AssumeCompleted)
                )
                allocZoneCollision(CAVE_FLOOR)
                for ((stage, inside, next) in
                    listOf(Triple(0, true, 0), Triple(3, false, 3), Triple(4, true, 6))) {
                    player.setVarBit(STAGE, stage)
                    player.placeAt(OUTSIDE)
                    enterCaves()
                    assertEquals(inside, player.coords == CAVE_FLOOR, "stage $stage")
                    assertEquals(next, player.vars[STAGE])
                }
            } finally {
                QuestRequirements.install(previous)
            }
        }

    private fun GameTestScope.talkToLord() {
        player.ifClose()
        val type = checkNotNull(ServerCacheManager.getNpc(LORD.asRSCM(RSCMType.NPC)))
        val lord = spawnNpc(HOUSE.translateX(1), type)
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(lord))) }
        advance()
        repeat(20) {
            val (chat, button) = CHATS.firstOrNull { player.ui.containsModal(it.first) } ?: return
            val goodbye = if (chat == "interface.chatmenu") 4 else -1
            val modal = UserInterface(chat.asRSCM(RSCMType.INTERFACE))
            player.ui.queueClose(checkNotNull(player.ui.modals.getComponent(modal)))
            player.resumeActiveCoroutine(ResumePauseButtonInput(button, goodbye))
            advance()
        }
        error("The conversation does not end.")
    }

    private fun GameTestScope.enterCaves() {
        val cave = placeMapLoc(OUTSIDE.translateX(1), "loc.hosidiusquest_cave_entrance")
        val type = checkNotNull(ServerCacheManager.getObject(cave.id))
        player.withProtectedAccess {
            check(eventBus.publish(this, LocEvents.Op1(cave, cave, type)))
        }
        advance(ticks = 3)
    }

    private companion object {
        val HOUSE = CoordGrid(1781, 3570)
        val OUTSIDE = CoordGrid(1643, 3450)
        val CAVE_FLOOR = CoordGrid(1646, 9848)
        val CHATS =
            listOf(
                "interface.chat_left" to "component.chat_left:continue",
                "interface.chat_right" to "component.chat_right:continue",
                "interface.chatmenu" to "component.chatmenu:options",
            )
        const val STAGE = "varbit.hosidiusquest"
        const val LORD = "npc.hosidiusquest_lord"
        const val ACCORD = "obj.hosidiusquest_accord"
        const val PAGE = "obj.veos_memoirs_hos_page"
        const val COINS = "obj.coins"
    }
}

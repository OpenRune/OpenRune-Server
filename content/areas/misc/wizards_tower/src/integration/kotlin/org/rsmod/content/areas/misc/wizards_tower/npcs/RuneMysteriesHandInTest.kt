package org.rsmod.content.areas.misc.wizards_tower.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.areas.city.varrock.npcs.Aubury
import org.rsmod.content.quest.area.lumbridge.RuneMysteriesQuest.Companion.AIR_TALISMAN
import org.rsmod.content.quest.area.lumbridge.RuneMysteriesQuest.Companion.RESEARCH_NOTES
import org.rsmod.content.quest.area.lumbridge.RuneMysteriesQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.lumbridge.RuneMysteriesQuest.Companion.STAGE_NOTES
import org.rsmod.content.quest.area.lumbridge.rmNotesGiven
import org.rsmod.content.quest.area.lumbridge.rmOwedTalisman
import org.rsmod.content.quest.manager.Quest
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class RuneMysteriesHandInTest {
    @Test
    fun GameTestState.`each interrupted page resumes without another notes hand-in or reward`() =
        runGameTest(ArchmageSedridor::class, Aubury::class) {
            startAtNotesStage()
            talk(AUBURY)
            repeat(2) { continueDialogue() }
            assertEquals(1, player.inv.count(RESEARCH_NOTES))
            player.clearPendingAction()

            handInNotes()
            player.clearPendingAction()
            talk(AUBURY)
            continueDialogue()
            continueDialogue(option = 2)
            repeat(2) { continueDialogue() }
            assertEquals(0, player.inv.count(RESEARCH_NOTES))

            for (page in 1..COMPLETION_PAGES) {
                talk(SEDRIDOR)
                repeat(page - 1) { continueDialogue() }
                assertEquals(STAGE_NOTES, player.vars["varp.runemysteries"])
                assertEquals(0, player.inv.count(RESEARCH_NOTES))
                assertEquals(0, player.inv.count(AIR_TALISMAN))
                player.clearPendingAction()
            }

            finishHandIn()
            assertCompletedWithTalismans(1)
            player.clearPendingAction()
            talk(SEDRIDOR)
            repeat(2) { continueDialogue() }
            assertCompletedWithTalismans(1)
        }

    @Test
    fun GameTestState.`a full pack completes the quest and keeps exactly one claim until there is space`() =
        runGameTest(ArchmageSedridor::class) {
            startAtNotesStage()
            player.fillInv(InvObj("obj.kebab", 1))
            player.inv.set(0, InvObj(RESEARCH_NOTES, 1))
            handInNotes()
            player.inv.set(0, InvObj("obj.kebab", 1))

            repeat(COMPLETION_PAGES + 1) { continueDialogue() }
            assertCompletedWithTalismans(0)
            assertEquals(true, player.rmOwedTalisman)

            player.clearPendingAction()
            talk(SEDRIDOR)
            repeat(3) { continueDialogue() }
            assertEquals(true, player.rmOwedTalisman)
            assertEquals(player.inv.size, player.inv.count("obj.kebab"))

            player.clearPendingAction()
            player.inv.set(0, null)
            talk(SEDRIDOR)
            repeat(2) { continueDialogue() }
            player.clearPendingAction()
            assertEquals(true, player.rmOwedTalisman)
            assertCompletedWithTalismans(0)

            talk(SEDRIDOR)
            repeat(3) { continueDialogue() }
            player.clearPendingAction()
            assertEquals(false, player.rmOwedTalisman)
            assertCompletedWithTalismans(1)
            assertEquals(player.inv.size - 1, player.inv.count("obj.kebab"))

            player.inv.set(0, null)
            talk(SEDRIDOR)
            repeat(2) { continueDialogue() }
            assertEquals(true, player.ui.containsModal("interface.chatmenu"))
            assertEquals(false, player.rmOwedTalisman)
            assertCompletedWithTalismans(0)
        }

    private fun GameTestScope.startAtNotesStage() {
        player.withProtectedAccess {
            check(checkNotNull(Quest.get("quest_runemysteries")).setQuestStage(this, STAGE_NOTES))
        }
    }

    private fun GameTestScope.handInNotes() {
        talk(SEDRIDOR)
        repeat(3) { continueDialogue() }
        assertEquals(true, player.rmNotesGiven)
        assertEquals(0, player.inv.count(RESEARCH_NOTES))
        assertEquals(0, player.inv.count(AIR_TALISMAN))
    }

    private fun GameTestScope.finishHandIn() {
        talk(SEDRIDOR)
        repeat(COMPLETION_PAGES) { continueDialogue() }
    }

    private fun GameTestScope.assertCompletedWithTalismans(count: Int) {
        assertEquals(STAGE_COMPLETE, player.vars["varp.runemysteries"])
        assertEquals(1, player.vars["varp.qp"])
        assertEquals(0, player.inv.count(RESEARCH_NOTES))
        assertEquals(count, player.inv.count(AIR_TALISMAN))
    }

    private fun GameTestScope.talk(type: String) {
        val npc = Npc(type, player.coords.translateZ(1))
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
    }

    private fun GameTestScope.continueDialogue(option: Int = -1) {
        val component = when {
            player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
            player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
            player.ui.containsModal("interface.objectbox") -> "component.objectbox:universe"
            player.ui.containsModal("interface.messagebox") -> "component.messagebox:continue"
            player.ui.containsModal("interface.chatmenu") -> "component.chatmenu:options"
            else -> error("No open dialogue")
        }
        val packed = component.asRSCM(RSCMType.COMPONENT)
        val sub = if (component == "component.objectbox:universe") 0 else option
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), sub),
        )
    }

    private companion object {
        const val SEDRIDOR = "npc.head_wizard"
        const val AUBURY = "npc.aubury"
        const val COMPLETION_PAGES = 11
    }
}

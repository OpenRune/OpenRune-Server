package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onApNpc3
import org.rsmod.api.script.onApNpc4
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.interfaces.bank.openCollectionBox
import org.rsmod.content.interfaces.bank.tryOpenBank
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Yusuf : PluginScript() {
    override fun ScriptContext.startup() {
        for (yusuf in YUSUF) {
            onOpNpc1(yusuf) { talk(it.npc) }
            onApNpc1(yusuf) { overCounter(it.npc) { talk(it.npc) } }
            onOpNpc3(yusuf) { serve(it.npc) { tryOpenBank() } }
            onApNpc3(yusuf) { overCounter(it.npc) { serve(it.npc) { tryOpenBank() } } }
            onOpNpc4(yusuf) { serve(it.npc) { openCollectionBox() } }
            onApNpc4(yusuf) { overCounter(it.npc) { serve(it.npc) { openCollectionBox() } } }
        }
    }

    private suspend fun ProtectedAccess.overCounter(npc: Npc, action: suspend () -> Unit) {
        if (isWithinApRange(npc, distance = COUNTER_RANGE)) {
            action()
        }
    }

    private suspend fun ProtectedAccess.serve(npc: Npc, action: () -> Unit) {
        if (QuestRequirements.hasCompleted(player, CORSAIR_CURSE)) {
            action()
        } else {
            startDialogue(npc) { bankClosed() }
        }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        startDialogue(npc) {
            if (QuestRequirements.hasCompleted(player, CORSAIR_CURSE)) {
                bankOpen()
            } else {
                bankClosed()
            }
        }
    }

    private suspend fun Dialogue.bankClosed() {
        chatNpc(neutral, "Bank's closed. Go away.")
    }

    private suspend fun Dialogue.bankOpen() {
        chatNpc(quiz, "I've agreed to let you use the bank. What do you want today?")
        while (true) {
            val choice =
                choice5(
                    ODD_BANK,
                    1,
                    "I'd like to access my bank account, please.",
                    2,
                    "I'd like to check my PIN settings.",
                    3,
                    "I'd like to collect items.",
                    4,
                    WANT_NOTHING,
                    5,
                )
            when (choice) {
                1 -> oddBank()
                2 -> {
                    access.tryOpenBank()
                    return
                }
                3 -> {
                    access.ifOpenMainModal("interface.bankpin_settings")
                    return
                }
                4 -> {
                    access.openCollectionBox()
                    return
                }
                else -> {
                    chatPlayer(neutral, WANT_NOTHING)
                    chatNpc(neutral, "Then you shall get it.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.oddBank() {
        chatPlayer(quiz, ODD_BANK)
        chatNpc(
            neutral,
            "It's an odd-looking town. Those Corsairs are basically no better than pirates, you " +
                "know, and the adventurers they bring in are worse. That's why I keep a cannon " +
                "for protection.",
        )
        chatNpc(quiz, "Anyway, did you want something?")
    }

    private companion object {
        const val COUNTER_RANGE = 2
        const val ODD_BANK = "This is an odd-looking bank."
        const val WANT_NOTHING = "I want nothing."

        val YUSUF =
            listOf(
                "npc.corscurs_banker_1op",
                "npc.corscurs_banker_allops",
                "npc.corscurs_banker_multi",
            )
    }
}

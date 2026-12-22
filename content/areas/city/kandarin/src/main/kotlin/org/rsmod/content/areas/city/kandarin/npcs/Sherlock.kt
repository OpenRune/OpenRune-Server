package org.rsmod.content.areas.city.kandarin.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Sherlock : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.sherlock") { startDialogue(it.npc) { sherlock() } }
    }

    private suspend fun Dialogue.sherlock() {
        chatPlayer(quiz, "Hey, who're you?")
        chatNpc(happy, "I'm Sherlock, master of clues and challenges.")
        chatPlayer(quiz, "Clues and challenges?")
        chatNpc(
            neutral,
            "If you find a scroll that requires my attention, bring it to me and I shall handle it.",
        )
        chatPlayer(neutral, "I will! but...")
        chatPlayer(quiz, "You're not wearing a shirt?")
        chatNpc(happy, "Yeah, no shirt Sherlock.....")
    }
}

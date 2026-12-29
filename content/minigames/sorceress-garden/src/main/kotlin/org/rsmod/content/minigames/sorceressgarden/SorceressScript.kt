package org.rsmod.content.minigames.sorceressgarden

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.menu
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SorceressScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.arabian_sorceress") { startDialogue(it.npc) { talk() } }
    }

    private suspend fun Dialogue.talk() {
        chatNpc(angry, "Who are you and what do you want?")
        val answer =
            menu(
                NONE_OF_YOUR_BUSINESS to NONE_OF_YOUR_BUSINESS,
                HERE_TO_KILL to HERE_TO_KILL,
                SQIRKS_PLEASE to SQIRKS_PLEASE,
                PASSING_BY to PASSING_BY,
            )
        when (answer) {
            NONE_OF_YOUR_BUSINESS -> {
                chatPlayer(angry, NONE_OF_YOUR_BUSINESS)
                chatPlayer(angry, "I go where I like and do what I like.")
                chatNpc(angry, "Not in my house. Be gone!")
                throwOut()
            }
            HERE_TO_KILL -> {
                chatPlayer(angry, HERE_TO_KILL)
                chatNpc(angry, "I think not!")
                throwOut()
            }
            SQIRKS_PLEASE -> askForSqirks()
            else -> chatPlayer(neutral, PASSING_BY)
        }
    }

    // TODO: players who completed Beneath Cursed Sands name Selim instead of Osman.
    private suspend fun Dialogue.askForSqirks() {
        chatPlayer(quiz, SQIRKS_PLEASE)
        chatNpc(quiz, "What do you want them for?")
        chatPlayer(neutral, "Someone asked me to bring them some.")
        chatNpc(quiz, "Who?")
        chatPlayer(neutral, "Osman.")
        chatNpc(
            angry,
            "In that case I'm sorry, but you can't. I have had a falling out with him recently " +
                "and would rather not oblige him.",
        )
    }

    // UNVERIFIED: the effects and the exact tile, the wiki only says outside of her house.
    private suspend fun Dialogue.throwOut() {
        npc?.say("Be gone, intruder!")
        npc?.spotanim("spotanim.curse_casting", height = 92)
        delay(2)
        access.telejump(OUTSIDE, TeleportType.Exempt)
    }

    private companion object {
        const val NONE_OF_YOUR_BUSINESS = "None of your business!"
        const val HERE_TO_KILL = "I'm here to kill you!"
        const val SQIRKS_PLEASE = "Can I have some sq'irks please?"
        const val PASSING_BY = "I'm just passing by."
        val OUTSIDE = CoordGrid(3321, 3143)
    }
}

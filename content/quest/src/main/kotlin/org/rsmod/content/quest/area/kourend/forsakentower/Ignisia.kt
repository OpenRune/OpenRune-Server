package org.rsmod.content.quest.area.kourend.forsakentower

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Ignisia @Inject constructor(private val quest: ForsakenTowerQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.wint_master_pyromancer") {
            startDialogue(it.npc) { if (player.metIgnisia) welcomeBack() else introduce() }
        }
    }

    private suspend fun Dialogue.introduce() {
        chatNpc(neutral, "Welcome, ${sibling()}.")
        chatPlayer(quiz, "Er... Are we related?")
        chatNpc(
            neutral,
            "We are all related, ${sibling()}, for we are all children of the flame.",
        )
        chatPlayer(confused, "Okayyy...")
        chatPlayer(quiz, "So what is this place?")
        chatNpc(
            neutral,
            "You stand before the Doors of Dinh. Behind them lies the prison of the Wintertodt.",
        )
        chatPlayer(quiz, "What's a Wintertodt?")
        chatNpc(
            neutral,
            "We do not know what it is. All we know is that it threatens to snuff out every " +
                "flame in this land and plunge the world into eternal darkness.",
        )
        chatPlayer(neutral, "Oh dear... We should probably do something about that.")
        chatNpc(
            neutral,
            "That is why we are here, ${sibling()}. Ever since the Wintertodt was imprisoned, " +
                "members of the Order of the Sacred Flame, or Pyromancers as we're often known, " +
                "have stood vigil over this place.",
        )
        chatNpc(
            neutral,
            "But alas, despite our best efforts, the Wintertodt is growing in power again.",
        )
        chatPlayer(quiz, "Well that's just no good. Is there anything I can do to help?")
        chatNpc(
            neutral,
            "Our order searches tirelessly for a way to defeat the Wintertodt. Until we discover " +
                "it, the Wintertodt must be held at bay.",
        )
        if (canFaceWintertodt()) {
            chatNpc(
                neutral,
                "Pass through the Doors of Dinh to the prison within. You will find the finest " +
                    "of our order channeling the power of the sacred flame into the Wintertodt.",
            )
            chatNpc(
                neutral,
                "Help them keep the holy fires lit so that they can keep the Wintertodt subdued.",
            )
            explainFires()
        } else {
            chatNpc(
                neutral,
                "However, I fear your abilities are not great enough to withstand the cold of " +
                    "the Wintertodt. Learn the ways of the sacred flame and then return to me.",
            )
            mesbox(TOO_LOW)
        }
        player.metIgnisia = true
        chatNpc(neutral, ASSIST)
        answerQuestions(canHelp = false, farewell = "That's all thanks.")
    }

    private suspend fun Dialogue.welcomeBack() {
        chatNpc(neutral, "Welcome back, ${sibling()}. How may I be of assistance?")
        answerQuestions(canHelp = true, farewell = "I'm fine thanks.")
    }

    private suspend fun Dialogue.answerQuestions(canHelp: Boolean, farewell: String) {
        val topics =
            listOfNotNull(WINTERTODT, PYROMANCERS, YOURSELF, HELP.takeIf { canHelp }, farewell)
        while (true) {
            when (menu(topics.map { it to it })) {
                WINTERTODT -> describeWintertodt()
                PYROMANCERS -> describePyromancers()
                YOURSELF -> describeHerself()
                HELP -> offerHelp()
                else -> {
                    chatPlayer(neutral, farewell)
                    chatNpc(neutral, "May the sacred flame guide you, ${sibling()}.")
                    return
                }
            }
            chatNpc(neutral, ASSIST)
        }
    }

    private suspend fun Dialogue.describeWintertodt() {
        chatPlayer(quiz, WINTERTODT)
        chatNpc(
            neutral,
            "Do you feel the winds of winter as they lick across the land? This is the power of " +
                "the Wintertodt. We know not what it is nor from where it came. Only that it " +
                "wields the power of Winter itself.",
        )
        chatNpc(
            neutral,
            "The ground on which we stand was once full of light, full of life. But then the " +
                "Wintertodt came. Now the fires of these lands burn no more.",
        )
    }

    private suspend fun Dialogue.describePyromancers() {
        chatPlayer(quiz, PYROMANCERS)
        chatNpc(
            neutral,
            "We are the Order of the Sacred Flame, formed over a thousand years ago when the " +
                "Wintertodt first threatened Great Kourend.",
        )
        chatNpc(
            neutral,
            "We fought against the Wintertodt until we managed to lure it behind Dinh's great " +
                "Doors. Our task did not end there though, for we always knew that the " +
                "Wintertodt would rise again.",
        )
    }

    private suspend fun Dialogue.describeHerself() {
        chatPlayer(quiz, YOURSELF)
        chatNpc(
            neutral,
            "I am Ignisia, Grand Master of the Order of the Sacred Flame. I have served our " +
                "Order faithfully since I passed the Trials of Fire before the Ascent of Arceuus.",
        )
    }

    private suspend fun Dialogue.offerHelp() {
        chatPlayer(quiz, HELP)
        if (!canFaceWintertodt()) {
            chatNpc(
                neutral,
                "You are not currently strong enough to face the Wintertodt. Learn the ways of " +
                    "the sacred flame and then return here.",
            )
            mesbox(TOO_LOW)
            return
        }
        if (quest.hasReached(player, STAGE_COMPLETE)) {
            chatNpc(
                neutral,
                "The Wintertodt is no longer growing in strength but it still needs to be held " +
                    "back. Head into the prison and keep the holy fires lit so that our order " +
                    "may keep the evil at bay.",
            )
        } else {
            chatNpc(
                neutral,
                "We must hold back the Wintertodt until we can find a way to defeat it. Head " +
                    "into the prison and keep the holy fires lit so that our order may keep the " +
                    "evil at bay.",
            )
        }
        explainFires()
    }

    private suspend fun Dialogue.explainFires() {
        chatPlayer(quiz, "How can I do that?")
        chatNpc(
            neutral,
            "You will find the roots of the great Bruma tree have crept into the prison. Chop " +
                "the roots and use them to keep the sacred flame alive.",
        )
        chatPlayer(quiz, "Anything else?")
        chatNpc(
            neutral,
            "You can use the herbs of the Bruma tree to make Rejuvenation potions. Give these to " +
                "any of our order who fall to the cold of the Wintertodt before they succumb to " +
                "the darkness.",
        )
    }

    private fun Dialogue.canFaceWintertodt(): Boolean =
        player.statBase("stat.firemaking") >= FIREMAKING_LEVEL

    private fun Dialogue.sibling(): String = if (player.isMale) "brother" else "sister"

    private companion object {
        const val FIREMAKING_LEVEL = 50
        const val TOO_LOW =
            "You require at least $FIREMAKING_LEVEL Firemaking to take on the Wintertodt."
        const val ASSIST = "How else may I be of assistance?"
        const val WINTERTODT = "Tell me about the Wintertodt."
        const val PYROMANCERS = "Tell me about the Pyromancers."
        const val YOURSELF = "Tell me about yourself."
        const val HELP = "What can I do to help?"
    }
}

package org.rsmod.content.minigames.roguesden

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * UNVERIFIED: what he says about the place, the refusals for low levels and the lines for a player
 * who still carries a jewel are the wiki's, and so are the expressions that go with them.
 */
class BrianORichard : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(BRIAN) { talkTo(it.npc) }
    }

    private suspend fun ProtectedAccess.talkTo(brian: Npc) =
        startDialogue(brian) {
            if (player.mazeExplained) {
                chatNpc(happy, "Hi again, what can I do for you?")
                offerAnotherGo()
            } else {
                chatNpc(happy, "Hi there, looking for a challenge are you?")
                offerChallenge()
            }
        }

    private suspend fun Dialogue.offerChallenge() {
        val answer =
            choice3(
                "Yes actually, what've you got?", ACCEPT,
                "What is this place?", ASK,
                "No thanks.", DECLINE,
            )
        when (answer) {
            ACCEPT -> {
                chatPlayer(quiz, "Yes actually, what've you got?")
                explainMaze()
            }
            ASK -> {
                explainPlace()
                offerChallenge()
            }
            DECLINE -> chatPlayer(neutral, "No thanks.")
        }
    }

    private suspend fun Dialogue.explainMaze() {
        val tooLow = LEVEL_NAMES.entries.firstOrNull { (stat, _) -> player.statBase(stat) < LEVEL }
        if (tooLow != null) {
            chatNpc(
                sad,
                "Shame, I don't think I have anything for you. Train up your ${tooLow.value} " +
                    "skill to at least $LEVEL and I might be able to help you out.",
            )
            return
        }
        chatNpc(
            happy,
            "Aha, I have the perfect thing for you! See if you can get to the centre of my maze, " +
                "the further you get the greater the rewards. There's even some special prizes " +
                "if you make it right to the end.",
        )
        val answer =
            choice3(
                "Ok that sounds good!", ACCEPT,
                "What is this place?", ASK,
                "Actually I think I'll pass thanks.", DECLINE,
            )
        when (answer) {
            ACCEPT -> {
                chatPlayer(happy, "Ok that sounds good!")
                player.mazeExplained = true
                chatNpc(
                    happy,
                    "Great! When you enter the maze, I'll give you a jewel - it'll allow you to " +
                        "get out of the maze at any time. However that's all you're allowed to " +
                        "take in with you, no cheating!",
                )
                chatNpc(
                    happy,
                    "Oh one last thing, if you happen to see my harmonica I'd really like to " +
                        "have it back.",
                )
            }
            ASK -> {
                explainPlace()
                offerChallenge()
            }
            DECLINE -> chatPlayer(neutral, "Actually I think I'll pass thanks.")
        }
    }

    private suspend fun Dialogue.offerAnotherGo() {
        val answer =
            choice3(
                "I want to try the maze again!", ACCEPT,
                "What is this place?", ASK,
                "Nothing thanks.", DECLINE,
            )
        when (answer) {
            ACCEPT -> {
                chatPlayer(happy, "I want to try the maze again!")
                if (JEWEL in player.inv) {
                    chatNpc(happy, "Great, well you've already got a jewel so away you go!")
                } else {
                    chatNpc(
                        happy,
                        "Certainly, when you enter the maze I'll give you another jewel. Good luck!",
                    )
                }
            }
            ASK -> {
                explainPlace()
                offerAnotherGo()
            }
            DECLINE -> chatPlayer(neutral, "Nothing thanks.")
        }
    }

    private suspend fun Dialogue.explainPlace() {
        chatPlayer(quiz, "What is this place?")
        chatNpc(
            happy,
            "Ah welcome to my humble home, well actually it belongs to mummsie but she's getting " +
                "on a bit so I look after the place for her.",
        )
        chatNpc(happy, "So are you interested in a challenge?")
    }

    private companion object {
        const val ACCEPT = 1
        const val ASK = 2
        const val DECLINE = 3
        const val LEVEL = 50
        val LEVEL_NAMES = linkedMapOf("stat.thieving" to "Thieving", "stat.agility" to "Agility")
    }
}

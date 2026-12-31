package org.rsmod.content.quest.area.kourend.queenofthieves

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.LETTER
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_IN_WARRENS
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_LETTER_GIVEN
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_PROOF_FOUND
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TomasLawry @Inject constructor(private val quest: QueenOfThievesQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.piscquest_official_visible") { startDialogue(it.npc) { tomas() } }
    }

    private suspend fun Dialogue.tomas() {
        val stage = quest.stage(player)
        if (stage == STAGE_COMPLETE) {
            boast()
            return
        }
        chatPlayer(happy, "Hello.")
        if (stage == STAGE_LETTER_GIVEN) {
            chatNpc(happy, "Hello. Thanks again for your help.")
            return
        }
        chatNpc(neutral, "Greetings. What can I do for you?")
        if (stage == 0) offerQuest() else discussQuest(stage)
    }

    private suspend fun Dialogue.offerQuest() {
        when (choice3(BUSINESS, 1, LOOKING_FOR_QUEST, 2, NOTHING, 3)) {
            1 -> {
                chatPlayer(quiz, BUSINESS)
                chatNpc(
                    neutral,
                    "I'm conducting important business here for the Kourend Council.",
                )
                if (!isInterested("Anything I can help with?")) return
                if (!quest.meetsRequirements(player)) {
                    chatNpc(neutral, "Hmm, I suppose I could use some assistance. $NOT_SUITABLE")
                    return
                }
                chatNpc(
                    neutral,
                    "Hmm, I suppose I could use some assistance. I'm here to investigate some " +
                        "unusual happenings in Port Piscarilius.",
                )
                chatPlayer(quiz, INVESTIGATING)
                explainGang()
            }
            2 -> {
                chatPlayer(happy, LOOKING_FOR_QUEST)
                if (!quest.meetsRequirements(player)) {
                    chatNpc(
                        neutral,
                        "Well there is something I could use some help with. $NOT_SUITABLE",
                    )
                    return
                }
                chatNpc(
                    neutral,
                    "Well there is something I could use some help with. I'm here on behalf of " +
                        "the Kourend Council to investigate some unusual happenings in Port " +
                        "Piscarilius.",
                )
                if (isInterested(INVESTIGATING)) explainGang()
            }
            3 -> sayGoodbye()
        }
    }

    private suspend fun Dialogue.isInterested(question: String): Boolean {
        while (true) {
            when (choice3(question, 1, COUNCIL, 2, GOOD_LUCK, 3)) {
                1 -> {
                    chatPlayer(quiz, question)
                    return true
                }
                2 -> {
                    chatPlayer(quiz, COUNCIL)
                    chatNpc(
                        neutral,
                        "Although it's called a kingdom, Great Kourend hasn't actually had a " +
                            "king for many years. These days Kourend is a republic and it is " +
                            "ruled by the Kourend Council.",
                    )
                    chatNpc(
                        neutral,
                        "The Council consists of four councillors who are elected by the people " +
                            "every four years. The current councillors are Councillor Hughes, " +
                            "Councillor Unkar, Councillor Orson and Councillor Andrews.",
                    )
                    chatNpc(quiz, "Can I help you with anything else?")
                }
                3 -> {
                    chatPlayer(neutral, GOOD_LUCK)
                    return false
                }
            }
        }
    }

    private suspend fun Dialogue.explainGang() {
        chatNpc(
            neutral,
            "Port Piscarilius is home to various gangs. They're a nuisance, but up until now we " +
                "haven't had much trouble in dealing with them.",
        )
        chatPlayer(quiz, "So what's the problem?")
        chatNpc(
            neutral,
            "A new gang calling themselves the Saviours of Kourend has recently formed. That's " +
                "not surprising as gangs come and go all of the time, but this one is different.",
        )
        chatPlayer(quiz, "How so?")
        chatNpc(
            neutral,
            "The Saviours of Kourend have been absorbing many of the other gangs. Within a few " +
                "weeks, they've already become the largest gang in Kourend and more join them " +
                "each day.",
        )
        chatNpc(
            neutral,
            "The talk amongst the people is that it's all down to their leader, a mysterious " +
                "figure known only as the Queen of Thieves.",
        )
        chatPlayer(
            happy,
            "Nice name. Why doesn't the ruler of Port Piscarilius do something about this?",
        )
        chatNpc(
            neutral,
            "Shauna Piscarilius is the ruler of Port Piscarilius, but she spends most of her " +
                "time galavanting around in that boat of hers rather than looking after her home.",
        )
        chatPlayer(happy, "Fair enough. So what do you need me for?")
        chatNpc(
            neutral,
            "Well my original plan was to infiltrate the gang to get close to the Queen and " +
                "capture her. However, I've been unable to make any progress. Apparently, I " +
                "don't look the part.",
        )
        chatPlayer(neutral, "Yeah not sure what that's all about. You clearly fit right in here.")
        chatNpc(
            neutral,
            "Quite right. They're quite insistent though, so someone else will need to give it a " +
                "go. You look like you might be just the type they're after.",
        )
        chatPlayer(quiz, "What are you trying to say?")
        chatNpc(neutral, "That you look poor.")
        chatPlayer(sad, "Oh...")
        chatNpc(neutral, "Anyway, if you're up for the task you'll need to $TASK")
        chatNpc(quiz, "So, do you think you can do it?")
        if (!startQuestPrompt(quest.quest)) {
            chatPlayer(neutral, "Nah.")
            chatNpc(neutral, "Fair enough. I'll be here if you change your mind.")
            return
        }
        chatPlayer(happy, "Absolutely.")
        quest.start(access)
        chatNpc(
            neutral,
            "Excellent. The Saviours of Kourend must have their headquarters somewhere nearby. " +
                "You should ask around town and see if anyone knows where they are. Good luck.",
        )
    }

    private suspend fun Dialogue.discussQuest(stage: Int) {
        if (!choice2(MY_QUEST, true, NOTHING, false)) {
            sayGoodbye()
            return
        }
        chatPlayer(neutral, MY_QUEST)
        chatNpc(quiz, "Very well. How goes things?")
        when {
            stage == STAGE_PROOF_FOUND && access.inv.contains(LETTER) -> handOverLetter()
            // UNVERIFIED: from which step on he stops explaining the task again.
            stage < STAGE_IN_WARRENS -> {
                chatPlayer(quiz, "What am I meant to be doing again?")
                chatNpc(neutral, "You need to $TASK")
                chatNpc(
                    neutral,
                    "The Saviours of Kourend headquarters will be somewhere nearby. You might be " +
                        "able to learn more by asking around town.",
                )
            }
            else -> {
                chatPlayer(neutral, "I'm still working on it.")
                chatNpc(neutral, "Well come back to me once you have the Queen of Thieves.")
            }
        }
    }

    private suspend fun Dialogue.handOverLetter() {
        chatPlayer(
            neutral,
            "I haven't had any luck finding the Queen of Thieves. However, I've come across this " +
                "letter which you might find interesting.",
        )
        if (!access.invDel(access.inv, LETTER).success) return
        quest.advance(player, STAGE_LETTER_GIVEN)
        objbox(LETTER, zoom = 400, "Tomas takes the letter.")
        chatNpc(
            neutral,
            "Blimey! Forget the Queen of Thieves. If this letter is to be believed, Councillor " +
                "Hughes is working with those vile Disciples of Yama. I must report this to the " +
                "Council immediately.",
        )
        if (choice2(GREAT, true, DISCIPLES, false)) {
            chatPlayer(happy, GREAT)
        } else {
            chatPlayer(quiz, DISCIPLES)
            chatNpc(
                neutral,
                "They're a group of deranged cultists that worship some sort of demon. They're " +
                    "not a big threat compared to the lizardmen, but they're still an enemy to " +
                    "Kourend.",
            )
            chatPlayer(neutral, "And Councillor Hughes is helping them? That's not good.")
            chatNpc(neutral, "Indeed. I must report this to the Council immediately.")
            chatPlayer(quiz, "So can I have a reward?")
        }
        chatNpc(
            happy,
            "You've done a great service to the people of Kourend. As I'm sure you know, there " +
                "is no greater reward than the satisfaction of a job well done.",
        )
        chatPlayer(sad, "Oh...")
        chatNpc(neutral, "Now be on your way. I have a lot of work to do.")
    }

    private suspend fun Dialogue.boast() {
        chatPlayer(happy, "Hello Tomas. How's things?")
        chatNpc(
            happy,
            "Very well thank you. My work in bringing down Councillor Hughes means that I'm " +
                "finally starting to get the recognition that I deserve.",
        )
        chatPlayer(angry, "But that was my work!")
        chatNpc(
            happy,
            "Yes, yes, very good job. I'll make sure to mention you in my acceptance speech when " +
                "I'm voted in as her replacement.",
        )
    }

    private suspend fun Dialogue.sayGoodbye() {
        chatPlayer(neutral, NOTHING)
        chatNpc(neutral, "Very well. Until next time.")
    }

    private companion object {
        const val BUSINESS = "What are you doing here?"
        const val LOOKING_FOR_QUEST = "I'm looking for a quest."
        const val NOTHING = "Nothing thanks."
        const val INVESTIGATING = "What are you investigating?"
        const val COUNCIL = "What's the Kourend Council?"
        const val GOOD_LUCK = "Well good luck with that."
        const val MY_QUEST = "Let's talk about my quest."
        const val GREAT = "Great! So can I have a reward?"
        const val DISCIPLES = "What do you know of the Disciples of Yama?"
        const val NOT_SUITABLE = "However, you're not really the person I need for this task."
        const val TASK =
            "infiltrate the Saviours of Kourend, find the Queen of Thieves, apprehend her and " +
                "then bring her to me."
    }
}

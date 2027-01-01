package org.rsmod.content.quest.area.kourend.depthsofdespair

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.ACCORD
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_ACCORD_FOUND
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_ASK_GALANA
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HosidiusHousehold @Inject constructor(private val quest: DepthsOfDespairQuest) :
    PluginScript() {

    override fun ScriptContext.startup() {
        onOpNpc1("npc.hosidiusquest_lord") { startDialogue(it.npc) { lordKandur() } }
        onOpNpc1("npc.hosidiusquest_lady") { startDialogue(it.npc) { elena() } }
        onOpNpc1("npc.hosidiusquest_butler") { startDialogue(it.npc) { jarvis() } }
        onOpNpc1("npc.hosidiusquest_chef") { startDialogue(it.npc) { olivia() } }
        onOpNpc1("npc.hosidiusquest_son_home") { startDialogue(it.npc) { artur() } }
    }

    private suspend fun Dialogue.lordKandur() {
        chatPlayer(happy, "Hello.")
        when (quest.stage(player)) {
            0 -> offerQuest()
            in STAGE_STARTED until STAGE_ACCORD_FOUND -> {
                chatNpc(quiz, "Hello there. Have you found my son yet?")
                chatPlayer(neutral, "Not yet.")
                chatNpc(
                    neutral,
                    "I suggest you begin your search by talking to my family and servants. One of " +
                        "them might know where he's gone.",
                )
            }
            STAGE_ACCORD_FOUND -> returnAccord()
            else -> {
                chatNpc(neutral, "Hello there.")
                if (quest.isOwedReward(player)) {
                    chatNpc(
                        neutral,
                        "I assume you're after that reward I promised you. Here you go.",
                    )
                    if (!quest.claimReward(access)) {
                        // UNVERIFIED: the message without enough room.
                        access.mes("You do not have enough inventory space for the full reward.")
                    }
                }
                askAway()
            }
        }
    }

    private suspend fun Dialogue.offerQuest() {
        chatNpc(neutral, "Hello there.")
        val choice = choice3("Who are you?", 1, OFFER_HELP, 2, "Goodbye.", 3)
        if (choice == 3) {
            sayGoodbye()
            return
        }
        if (choice == 1) {
            chatPlayer(quiz, "Who are you?")
            chatNpc(quiz, "I am Lord Kandur Hosidius, ruler of this city. Who are you?")
            chatPlayer(neutral, "I'm ${player.displayName}.")
            chatNpc(
                sad,
                "Pleased to meet you ${player.displayName}. It is a shame we could not meet in " +
                    "better circumstances.",
            )
        }
        chatPlayer(quiz, OFFER_HELP)
        if (!quest.meetsRequirements(player)) {
            chatNpc(
                sad,
                "Our family is in dire need of assistance. Alas, I do not feel I can trust you " +
                    "enough to involve you in this.",
            )
            return
        }
        chatNpc(
            sad,
            "Our family is in dire need of assistance. My eldest son, Artur, has gone missing and " +
                "we could desperately use some help in finding him.",
        )
        chatNpc(
            sad,
            "Would you be willing to assist us? You will be rewarded if you bring him home safe.",
        )
        if (!startQuestPrompt(quest.quest)) {
            chatPlayer(neutral, "No. I'm afraid I have other things to be doing.")
            chatNpc(
                sad,
                "I'm sorry to hear that. If you change your mind please return to me as soon as " +
                    "you can.",
            )
            return
        }
        chatPlayer(neutral, "I can help. What do you need me to do?")
        quest.start(access)
        chatNpc(
            neutral,
            "Thank you friend. I suggest you begin your search by talking to my family and " +
                "servants. One of them might know where Artur has gone.",
        )
    }

    private suspend fun Dialogue.returnAccord() {
        chatNpc(
            happy,
            "Hello there. Artur is safely back home again. I hear we have you to thank for that.",
        )
        chatPlayer(neutral, "All in a days work.")
        chatNpc(
            neutral,
            "He also said that you managed to recover the original copy of the Royal Accord of " +
                "Twill.",
        )
        if (player.inv.count(ACCORD) == 0) {
            chatPlayer(neutral, "I did. I don't have it with me though.")
            chatNpc(neutral, "Well go fetch it and bring it here.")
            return
        }
        chatPlayer(neutral, "I did. I assume you'll be wanting it.")
        chatNpc(
            neutral,
            "Yes. I'll make sure it's well looked after. Now as for that reward I promised.",
        )
        val lord = npc
        quest.complete(access) {
            if (lord != null) {
                startDialogue(lord) {
                    chatNpc(quiz, "Is there anything else I can do for you?")
                    askAway()
                }
            }
        }
    }

    private suspend fun Dialogue.askAway() {
        while (true) {
            when (choice4(ABOUT_YOURSELF, 1, ABOUT_HOSIDIUS, 2, ABOUT_PLANS, 3, "Goodbye.", 4)) {
                1 -> aboutHimself()
                2 -> aboutHosidius()
                3 -> aboutPlans()
                else -> {
                    sayGoodbye()
                    return
                }
            }
            chatNpc(quiz, "Anything else I can help you with?")
        }
    }

    private suspend fun Dialogue.sayGoodbye() {
        chatPlayer(neutral, "Goodbye.")
        chatNpc(neutral, "Until next time.")
    }

    private suspend fun Dialogue.aboutHimself() {
        chatPlayer(quiz, ABOUT_YOURSELF)
        chatNpc(
            neutral,
            "I am Kandur Hosidius and I am the lord of Hosidius, the city of farmers and chefs. I " +
                "live here with my wife, Elena, and my two sons, Artur and Pandur.",
        )
        chatNpc(
            neutral,
            "My family and I have a peaceful existence here. That's mainly because I care not for " +
                "the politics of the other houses. I instead devote my time to more meaningful " +
                "pursuits.",
        )
        chatPlayer(quiz, "Such as?")
        chatNpc(
            neutral,
            "Ensuring that Kourend is well fed. We may live in gentle times now but who knows how " +
                "long it will be that way. Sooner or later another war or long winter will hit " +
                "us. History has proven that.",
        )
    }

    private suspend fun Dialogue.aboutHosidius() {
        chatPlayer(quiz, ABOUT_HOSIDIUS)
        chatNpc(
            neutral,
            "Hosidius is home to the farmers and chefs of Kourend. We are the main food supplier " +
                "to the kingdom and we ensure that her people are fed.",
        )
        chatNpc(
            neutral,
            "We also own more land than the other Kourend houses. We need the extra space for all " +
                "of our crops.",
        )
        chatPlayer(quiz, "Do the other houses not get annoyed at how much land you have?")
        chatNpc(
            neutral,
            "Sometimes. They know it is necessary though. There was once a time when the land was " +
                "shared equally. But then the great famine came, and Kourend did not have the " +
                "food to last through it.",
        )
        chatNpc(
            neutral,
            "After that, more space was given to Hosidius. We've had the most land ever since.",
        )
    }

    private suspend fun Dialogue.aboutPlans() {
        chatPlayer(quiz, ABOUT_PLANS)
        chatNpc(neutral, "Plans? My only plan is to keep providing food to this kingdom.")
        chatPlayer(
            quiz,
            "But what of the Royal Accord of Twill? You must have kept it for a reason.",
        )
        chatNpc(
            neutral,
            "I did. The Accord has the potential to be a powerful weapon, for words cut deeper " +
                "than a blade ever can. However, I have no need to use this weapon, not unless " +
                "the other houses give me reason to.",
        )
    }

    private suspend fun Dialogue.elena() {
        when (quest.stage(player)) {
            0 -> chatNpc(neutral, "Good day to you.")
            in STAGE_STARTED until STAGE_ACCORD_FOUND -> {
                chatPlayer(neutral, "Hello. I...")
                chatNpc(neutral, "You're the one helping to find our son.")
                chatPlayer(neutral, "Yes I...")
                chatNpc(
                    neutral,
                    "It's good that you're here to help. Artur is a good lad, but he does have a " +
                        "habit of biting off more than he can chew.",
                )
                chatPlayer(neutral, "I was wondering if...")
                chatNpc(neutral, "He's meant for greatness you know. He'll be a king one day.")
                chatPlayer(quiz, "Don't you mean...")
                chatNpc(
                    neutral,
                    "Lord. I meant to say lord. Now be on your way. Artur needs your help.",
                )
            }
            else -> {
                chatNpc(
                    neutral,
                    "Thank you for finding our son. You've done this kingdom a great service.",
                )
                chatPlayer(neutral, "It's no...")
                chatNpc(
                    neutral,
                    "I do wonder if his father could have done more though. My brother would have " +
                        "had the entire army out searching.",
                )
                chatPlayer(quiz, "Your brother...")
                chatNpc(
                    neutral,
                    "My brother is Lord Shiro Shayzien. He commands the Shayzien Army. A luxury " +
                        "my husband doesn't have.",
                )
                chatPlayer(quiz, "So you...")
                chatNpc(
                    neutral,
                    "Maybe it doesn't always have to be that way. Things may well soon be " +
                        "different. Now be on your way, I have things to do.",
                )
            }
        }
    }

    private suspend fun Dialogue.jarvis() {
        val greeting = if (access.isBodyTypeA()) "Good day sir." else "Good day madam."
        when (quest.stage(player)) {
            0 -> chatNpc(neutral, greeting)
            STAGE_STARTED -> {
                chatNpc(neutral, greeting)
                chatPlayer(
                    quiz,
                    "Hello. I'm helping Lord Hosidius find his missing son. I was wondering if " +
                        "you could help me.",
                )
                chatNpc(
                    neutral,
                    "I'm afraid I know not where Artur has gone. I do not speak to him much. He " +
                        "keeps himself to himself.",
                )
                chatNpc(
                    neutral,
                    "However, I've noticed him speaking to Olivia before. Maybe she can help.",
                )
                chatPlayer(neutral, "Great, thanks.")
            }
            in STAGE_ASK_GALANA until STAGE_ACCORD_FOUND ->
                chatNpc(neutral, "$greeting I hope your quest is going well.")
            else ->
                chatNpc(
                    neutral,
                    "$greeting On behalf of the Hosidius family, I thank you for bringing Artur " +
                        "home.",
                )
        }
    }

    private suspend fun Dialogue.olivia() {
        when (quest.stage(player)) {
            0 -> chatNpc(neutral, "Sorry, I can't stop to talk.")
            STAGE_STARTED -> confess()
            in STAGE_ASK_GALANA until STAGE_ACCORD_FOUND -> {
                chatNpc(sad, "Please bring Artur back.")
                chatPlayer(quiz, "Where should I be looking again?")
                chatNpc(
                    sad,
                    "He's been spending a lot of time in the Arceuus Library. He mentioned a " +
                        "librarian called Galana. Maybe she can help you.",
                )
                chatPlayer(neutral, "Thank you.")
            }
            else -> chatNpc(happy, "Thank you for bringing Artur home safe.")
        }
    }

    private suspend fun Dialogue.confess() {
        chatPlayer(
            quiz,
            "Hello, I'm helping Lord Hosidius find his missing son. I was wondering if you had " +
                "any idea where he might have gone?",
        )
        chatNpc(sad, "I'm sorry, but I don't know anything.")
        chatPlayer(quiz, "Are you sure?")
        chatNpc(sad, "Well... I err...")
        chatPlayer(quiz, "Err?")
        chatNpc(
            sad,
            "Oh this is awful. Please don't tell Lord Hosidius. He'll fire me if he finds out.",
        )
        chatPlayer(
            neutral,
            "Calm down, you have nothing to fear from me. I just want to help find Artur. Do you " +
                "know where he is?",
        )
        chatNpc(sad, "Artur and I, we're...")
        chatPlayer(quiz, "You're in love aren't you?")
        chatNpc(sad, "Yes...")
        chatPlayer(neutral, "Well don't worry, your secret is safe with me.")
        chatNpc(
            sad,
            "Thank you. Before he went missing, Artur told me he was going to find the original " +
                "copy of the Royal Accord of Twill. That's where he will have gone.",
        )
        quest.advance(player, STAGE_STARTED, STAGE_ASK_GALANA)
        chatNpc(
            sad,
            "He's been spending a lot of time in the Arceuus Library recently, researching the " +
                "Accord. He mentioned a librarian called Galana. Maybe she can help you.",
        )
        chatPlayer(neutral, "Thank you.")
        chatNpc(sad, "Please bring Artur back.")
    }

    private suspend fun Dialogue.artur() {
        chatPlayer(happy, "Hello again Artur.")
        chatNpc(
            happy,
            "Hello ${player.displayName}. Thanks for your help in recovering the Accord.",
        )
        chatPlayer(neutral, "No problem.")
        if (quest.stage(player) < STAGE_COMPLETE) {
            chatNpc(
                neutral,
                "You should talk to my father. He will probably want to reward you.",
            )
            return
        }
        if (choice2(ACCORD_QUESTION, true, "Goodbye.", false)) {
            chatPlayer(quiz, ACCORD_QUESTION)
            chatNpc(neutral, GOLDEN_AGE)
            discussAccord("Fair enough. See you later.")
        } else {
            chatPlayer(neutral, "Goodbye.")
        }
    }

    private companion object {
        const val OFFER_HELP = "Anything I can help you with?"
        const val ABOUT_YOURSELF = "Tell me about yourself."
        const val ABOUT_HOSIDIUS = "Tell me about Hosidius."
        const val ABOUT_PLANS = "Tell me about your plans."
        const val ACCORD_QUESTION = "Why is the Accord important?"
    }
}

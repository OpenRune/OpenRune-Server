package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.intVarp
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Player

internal suspend fun Dialogue.willowOutside(quest: BelowIceMountain) {
    when (player.bimStage) {
        BimStage.NOT_STARTED -> {
            if (!meetWillow(quest)) {
                return
            }
            explainPlan()
            describeCrew()
        }
        BimStage.STARTED -> {
            explainPlan()
            describeCrew()
        }
        BimStage.HEARD_OF_CREW -> describeCrew()
        else -> whereIsEveryone()
    }
}

/** Returns `true` once the player is ready to go in, so that the caller can start the cutscene. */
internal suspend fun Dialogue.willowEntrance(): Boolean {
    when (player.bimStage) {
        BimStage.ALL_RECRUITED -> {
            chatPlayer(
                neutral,
                "That's everyone gathered. Interesting company for an archaeologist to keep...",
            )
            chatNpc(shifty, "*Shrugs* How many archaeologists do you actually know?")
            chatPlayer(neutral, "Well I-")
            chatNpc(
                neutral,
                "Exactly. So who are you to judge? Anyway, we're all here and ready to break " +
                    "in... Um, I mean excavate... the entrance.",
            )
            player.bimStage = BimStage.ENTRANCE_CUTSCENE
            chatNpc(quiz, "Are you ready? Who knows what's inside the ruins?")
        }
        BimStage.ENTRANCE_CUTSCENE ->
            chatNpc(neutral, "Are you finally ready to crack these ruins open?")
        else -> {
            whereIsEveryone()
            return false
        }
    }
    val ready = menu("Yes." to true, "No." to false, title = "Head into the ruins?")
    if (!ready) {
        chatPlayer(neutral, "I need a little bit more time to prepare.")
        chatNpc(angry, "Hurry up then! We've waited long enough.")
        return false
    }
    chatPlayer(neutral, "I'm ready as I'll ever be. Let's head in.")
    return true
}

internal suspend fun Dialogue.willowPostquest() {
    chatPlayer(quiz, "So this is where you scampered off to after the monster awoke?")
    chatNpc(shifty, "Look ${player.displayName}, it was a simple misunderstanding, that's all...")
    chatPlayer(angry, "Oh really? You threatening to kill me was just a misunderstanding?")
    chatNpc(shifty, "Things got a little heated down there, but we all made it out alive, right?")
    chatPlayer(angry, "Barely... I had to defeat that monster on my own!")
    chatPlayer(quiz, "What are you doing out here, anyway?")
    chatNpc(neutral, "We thought you'd rat us out to the authorities, so we came out here to hide.")
    chatNpc(
        neutral,
        "Plus, we heard there are some sealed tombs in the desert that haven't been touched in " +
            "hundreds of years...",
    )
    chatPlayer(neutral, "Ah, of course... scoping out your next grave to rob.")
}

private suspend fun Dialogue.meetWillow(quest: BelowIceMountain): Boolean {
    chatPlayer(quiz, "Hello there. What are you doing all the way out here?")
    if (player.questPoints < REQUIRED_QUEST_POINTS) {
        mesbox(
            "You need at least $REQUIRED_QUEST_POINTS quest points to start the Below Ice " +
                "Mountain quest.",
        )
        return false
    }
    chatNpc(shifty, "Just... looking around.")
    chatPlayer(quiz, "Oh, did you lose something?")
    chatNpc(shifty, "No... I found something. A door.")
    chatPlayer(quiz, "A door? I see doors all the time. What makes this one so special?")
    chatNpc(
        shifty,
        "It's buried beneath a tonne of rocks. Could be the entrance to some ancient ruins...",
    )
    chatPlayer(shocked, "Wow! Ancient ruins? Are you an archaeologist or something?")
    chatNpc(quiz, "Archaeologist? Me? Hmm...")
    chatNpc(
        happy,
        "Of course I am! I'm the greatest archaeologist of our time. The name's Willow! Have " +
            "you not heard of me?",
    )
    chatPlayer(quiz, "I'm afraid I haven't. Are you looking for a way into the ruins?")
    chatNpc(sad, "You bet I am, but I don't think there's any other way in.")
    chatPlayer(quiz, "Oh dear. Do you have another plan to get in?")
    chatNpc(
        neutral,
        "Potentially, but I won't be able to do it on my own. Nor can I leave the area. If I'm " +
            "not here to guard the entrance, some other archaeologist might come along and " +
            "steal the glory from me!",
    )
    chatNpc(quiz, "Maybe you could give me a hand? There could be untold riches inside the ruins!")
    if (!startQuestPrompt(quest.quest)) {
        chatPlayer(neutral, "Seems like you're in a bit of a pickle. Have fun with that.")
        return false
    }
    quest.start(access)
    chatPlayer(
        neutral,
        "A chance to uncover ancient ruins doesn't happen every day! Of course I'll help! I'm " +
            "${player.displayName} by the way. How do you plan to get in?",
    )
    return true
}

private suspend fun Dialogue.explainPlan() {
    chatNpc(
        neutral,
        "The entrance is covered in rocks and rubble - I don't think mining them will work.",
    )
    chatNpc(
        quiz,
        "We'll need something stronger. Who knows what could be inside the ruins. There could " +
            "be traps, or even monsters!",
    )
    chatNpc(shifty, "No, I think we'll need to get my old crew...")
    chatNpc(
        shifty,
        "...I mean, excavation team together. But you'll need to convince them to help us. We " +
            "didn't part on the best of terms.",
    )
    chatPlayer(quiz, "What happened?")
    player.bimStage = BimStage.HEARD_OF_CREW
    chatNpc(shifty, "We had a falling out after a, uhm... dig, went wrong.")
}

private suspend fun Dialogue.describeCrew() {
    chatPlayer(neutral, "Where can I find your old team, and how will they help?")
    chatNpc(
        neutral,
        "To get into the ruins we'll need to blow up all the rocks blocking the entrance.",
    )
    chatPlayer(
        quiz,
        "That doesn't sound too safe. What if we damage the ruins? Surely it's better to go " +
            "slower and preserve as much as we can?",
    )
    chatNpc(
        angry,
        "No! We need to get in there as soon as possible! Burntof the dwarf will do it. He's a " +
            "master with explosives.",
    )
    chatNpc(
        quiz,
        "From what I can remember, he's a fan of his drink. His favourite pub being the Rising " +
            "Sun Inn, in Falador - I'd look there first.",
    )
    chatNpc(
        neutral,
        "After we've blown the rocks away, we'll need someone to move all the rubble. Someone " +
            "strong.",
    )
    chatPlayer(happy, "I could do it! I'm quite strong myself.")
    chatNpc(
        laugh,
        "Ha ha ha! I don't think so. We need a real ${gendered("strongman", "strongwoman")} - " +
            "someone with muscles. An old friend of mine, Checkal, should be able to do all " +
            "the heavy lifting.",
    )
    chatPlayer(sad, "Oh okay... Where can I find him?")
    chatNpc(
        quiz,
        "Hmm... We had quite a rough falling out when we last spoke, but I heard he's hanging " +
            "around Barbarian Village.",
    )
    chatNpc(
        neutral,
        "Lastly, if my hunch is correct, this place will be covered in traps. We'll need my pal " +
            "Marley to disarm them. He's the best thief I know. Been doing it for years.",
    )
    chatNpc(
        neutral,
        "I have no idea where he is these days. But his cousin Charlie in Varrock may know. You " +
            "should talk to him. He's normally somewhere near the Blue Moon Inn.",
    )
    player.bimStage = BimStage.RECRUITING
    chatPlayer(
        neutral,
        "You have a rather interesting group of friends... but if they get us into the ruins, " +
            "I'm all for it.",
    )
    chatNpc(
        neutral,
        "Good luck. Once you've recruited one of the team, I'll meet them at the entrance. It's " +
            "on the west side of the mountain.",
    )
}

private suspend fun Dialogue.whereIsEveryone() {
    chatNpc(quiz, "Back again? What can I help you with?")
    while (true) {
        when (
            menu(
                "Where can I find Marley?" to 1,
                "Where can I find Checkal?" to 2,
                "Where can I find Burntof?" to 3,
                "Where can I find the entrance to the ruins?" to 4,
                "Nothing, thanks." to 5,
            )
        ) {
            1 -> {
                chatPlayer(quiz, "Where can I find Marley?")
                chatNpc(
                    neutral,
                    "Marley is an elusive one, to be honest. I have no idea where to find him. " +
                        "You should try talk to his cousin Charlie near the Blue Moon Inn in " +
                        "Varrock. Maybe he will know.",
                )
                chatNpc(quiz, "Need help finding anyone else?")
            }
            2 -> {
                chatPlayer(quiz, "Where can I find Checkal?")
                chatNpc(
                    neutral,
                    "Last I heard Checkal was hanging around Barbarian Village. Maybe you " +
                        "should head there to find him?",
                )
                chatNpc(quiz, "Need help finding anyone else?")
            }
            3 -> {
                chatPlayer(quiz, "Where can I find Burntof?")
                chatNpc(
                    neutral,
                    "Burntof likes to hang out at the Rising Sun Inn located in Falador.",
                )
                chatNpc(quiz, "Need help finding anyone else?")
            }
            4 -> {
                chatPlayer(quiz, "Where can I find the entrance to the ruins?")
                chatNpc(
                    neutral,
                    "On the western side of Ice Mountain. There's no way up on this side so " +
                        "you'll need to head east of here first and go around the dwarf colony " +
                        "to get there.",
                )
                chatPlayer(neutral, "Okay.")
            }
            else -> {
                chatPlayer(neutral, "Nothing, thanks.")
                chatNpc(
                    angry,
                    "Hurry up! It's not exactly exciting standing out here all day.",
                )
                return
            }
        }
    }
}

private val Player.questPoints by intVarp("varp.qp")

private const val REQUIRED_QUEST_POINTS = 16

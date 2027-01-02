package org.rsmod.content.skills.construction.rooms.heads

import org.rsmod.api.player.dialogue.Dialogue

internal suspend fun Dialogue.crawlingHand(head: MountedHead) = with(head) {
    val hand = mesanim("mesanim.crawling_hand")
    if (hostName != null) {
        chatPlayer(happy, "Hey, a crawling hand!")
        say(hand, "Yes, what?")
        chatPlayer(laugh, "$hostName must be pretty handy to have slayed that!")
        return@with
    }
    when (access.random.of(1..3)) {
        1 -> {
            chatPlayer(
                happy,
                "Hey, I was going to make some furniture, do you think you could lend a HAND?",
            )
            say(hand, "Very funny.")
        }
        2 -> {
            chatPlayer(quiz, "Hey, hand, do you want to know how I slayed you?")
            say(hand, "I don't know, how?")
            chatPlayer(laugh, "Because you're just a hand! You're ARMLESS!")
        }
        else -> {
            chatPlayer(quiz, "Hey, you're just a hand, right? So what do you eat?")
            say(hand, "Finger food, of course!")
        }
    }
}

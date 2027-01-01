package org.rsmod.content.skills.construction.rooms.heads

import org.rsmod.api.player.dialogue.Dialogue

private const val ABYSS = "<col=800000>THE ABYSS</col>"

internal suspend fun Dialogue.abyssalDemon(head: MountedHead) = with(head) {
    if (hostName != null) {
        chatPlayer(happy, "$hostName killed an abyssal demon! Cool!")
        say(angry, "Cool for $hostObject maybe. How would you like to be stuck on a wall?")
        return@with
    }
    say(quiz, "Have you considered visiting $ABYSS?")
    val reply =
        choice3(
            "I visit the abyss all the time!",
            1,
            "It's too scary for me!",
            2,
            "Could I get an abyssal whip?",
            3,
        )
    when (reply) {
        1 -> visitsOften(head)
        2 -> tooScary(head)
        else -> {
            chatPlayer(quiz, "Could I get an abyssal whip?")
            say(
                neutral,
                "You must take all your gold and all your most valued items, and take them into " +
                    "$ABYSS without weapons or armour.",
            )
            chatPlayer(quiz, "And then will I get an abyssal whip?")
            say(laugh, "You'll get an <col=800000>ABYSSAL WHIPPING</col>!")
            chatPlayer(bored, "That pun was abyssmal.")
        }
    }
}

private suspend fun Dialogue.visitsOften(head: MountedHead) = with(head) {
    chatPlayer(happy, "I visit the abyss all the time!")
    say(
        sad,
        "I bet you just rush through it though. Everyone there is in such a rush. No one stops " +
            "to appreciate the beauty of $ABYSS.",
    )
    val hurries =
        choice2(
            "I have to run through it quickly or I'll die!",
            true,
            "The abyss looks pretty ugly to me.",
            false,
        )
    if (hurries) {
        chatPlayer(worried, "I have to run through it quickly or I'll die!")
        say(neutral, "Death is a small thing compared to the beauty of $ABYSS.")
    } else {
        chatPlayer(neutral, "The abyss looks pretty ugly to me.")
        say(sad, "Poor deluded fool. There is no hope for you at all.")
    }
}

private suspend fun Dialogue.tooScary(head: MountedHead) = with(head) {
    chatPlayer(worried, "It's too scary for me!")
    say(quiz, "But does not the fear contribute to your appreciation of $ABYSS?")
    val onlyScared =
        choice2(
            "No, it's just scary.",
            true,
            "I suppose fear does heighten the senses.",
            false,
        )
    if (onlyScared) {
        chatPlayer(worried, "No, it's just scary.")
        say(
            sad,
            "Poor human. You must not judge $ABYSS by the standards of this world. You must " +
                "learn to embrace your fear as part of the experience of $ABYSS.",
        )
    } else {
        chatPlayer(neutral, "I suppose fear does heighten the senses.")
        say(
            happy,
            "Then you should enhance them further by raising the stakes. Next time you go to " +
                "$ABYSS you should take all your most valuable items with you.",
        )
    }
}

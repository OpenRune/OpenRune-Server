package org.rsmod.content.skills.construction.rooms.heads

import org.rsmod.api.player.dialogue.Dialogue

internal suspend fun Dialogue.cockatrice(head: MountedHead) = with(head) {
    if (hostName != null) {
        chatPlayer(happy, "Hey, a cockatrice!")
        say(sad, "$hostName deaded me! That wasn't very nice!")
        return@with
    }
    say(angry, "You deaded me!")
    chatPlayer(neutral, "Well, yes.")
    say(quiz, "What did you do that for?")
    val reason =
        choice3(
            "A slayer master told me to.",
            1,
            "So I could mount your head on my wall.",
            2,
            "I just wanted to.",
            3,
        )
    when (reason) {
        1 -> {
            chatPlayer(neutral, "A slayer master told me to.")
            say(sad, "Why do the slayer masters all pick on poor cockatrice?")
            chatPlayer(neutral, "They pick on lots of other creatures too.")
            say(angry, "Then mount one of them on your wall and let poor cockatrice rest in peace!")
        }
        2 -> {
            chatPlayer(happy, "So I could mount your head on my wall.")
            say(sad, "Another cockatrice falls victim to the dreaded mirror shield!")
            chatPlayer(happy, "Don't take it personally! You look good on my wall!")
            say(angry, "I don't care! I think I looked better with a body!")
        }
        else -> {
            chatPlayer(neutral, "I just wanted to.")
            say(angry, "You dirty rotten swine, you!")
            chatPlayer(worried, "Steady on...")
            say(angry, "I will kill you with my paralyzing-type magic eyes look!")
            say(neutral, "Dots appear in air between eyes and victim. Dot! Dot! Dotty!")
            chatPlayer(confused, "Er, nothing's happening...")
            say(
                neutral,
                "Concentrates mental power. Eyes narrow beak clenches veins on head stand out.",
            )
            say(angry, "Strain!")
            chatPlayer(
                neutral,
                "You're dead, cockatrice. Your eyes are glass beads. It won't work.",
            )
            say(angry, "STRA-A-AIN!")
            chatPlayer(bored, "I think I'll leave you to it.")
        }
    }
}

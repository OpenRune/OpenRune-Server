package org.rsmod.content.skills.construction.rooms.heads

import org.rsmod.api.player.dialogue.Dialogue

internal suspend fun Dialogue.kalphiteQueen(head: MountedHead) = with(head) {
    val angryQueen = mesanim("mesanim.poh_kq_angry")
    val laughingQueen = mesanim("mesanim.poh_kq_laugh")
    val happyQueen = mesanim("mesanim.poh_kq_happy")
    val idleQueen = mesanim("mesanim.poh_kq_idle")
    say(angryQueen, "Soft-thing! How dare you approach the queen of the kalphite?")
    if (hostName != null) {
        chatPlayer(happy, "$hostName killed you! I can do what I like.")
        say(
            happyQueen,
            "$hostName killed me but you could not. My successor will be as strong as me. Come " +
                "down to meet her, she is unafraid.",
        )
        return@with
    }
    chatPlayer(happy, "I killed you, remember?")
    say(
        happyQueen,
        "Yes, you killed this queen, but by now another will have risen up! One kalphite may " +
            "die but the hive goes on!",
    )
    say(
        idleQueen,
        "The kalphite race grows stronger every day, and our young feed on the blood of the " +
            "soft-things that invade from above!",
    )
    say(
        happyQueen,
        "Someday we will overrun the world again and all soft creatures will die. But we will " +
            "reserve the worst fate for those who have killed a queen and hung her head in " +
            "their house.",
    )
    say(
        idleQueen,
        "We will lay our eggs in your brain and you will not die until it explodes and a " +
            "million kalphite emerge to make a grand hive of all the world!",
    )
    if (choice2("You don't scare me!", true, "Please don't kill me!", false)) {
        chatPlayer(laugh, "You don't scare me!")
        say(
            idleQueen,
            "Your pitiful misplaced confidence is irrelevant. You will all die!",
        )
    } else {
        chatPlayer(mesanim("mesanim.scared"), "Please don't kill me!")
        say(
            laughingQueen,
            "Ha ha ha! It is too late for pleading now, pathetic mammal! Your fate is sealed!",
        )
    }
}

internal suspend fun Dialogue.vorkath(head: MountedHead) = with(head) {
    chatPlayer(happy, "A defeated dragon is a good dragon.")
    say(angry, "With the power of my 3 legs, I will get my revenge.")
    chatPlayer(
        laugh,
        "Sorry to tell you this... but you don't even have 3 legs now, you're a head.",
    )
    say(sad, "Who do I have to blame for this?")
    if (hostName != null) {
        chatPlayer(shifty, "You should probably talk to $hostName about that.")
        return@with
    }
    chatPlayer(shifty, "Erm... about that.")
    mesbox("Now seems like a good time to run...")
}

internal suspend fun Dialogue.alchemicalHydra(head: MountedHead) = with(head) {
    val hydra = mesanim("mesanim.poh_hydra_talk")
    chatPlayer(quiz, "You look a bit put out there, what's wrong?")
    say(hydra, "I will crush you with the power of all five heads!")
    chatPlayer(laugh, "Well three seem to be missing now!")
    say(hydra, "What? HOW?")
    if (hostName != null) {
        chatPlayer(shifty, "You should probably talk to $hostName about that.")
    } else {
        chatPlayer(shifty, "Well it might have been me.")
    }
}

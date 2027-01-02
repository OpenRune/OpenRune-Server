package org.rsmod.content.skills.construction.rooms.heads

import dev.openrune.types.MesAnimType
import org.rsmod.api.player.dialogue.Dialogue

private val Dialogue.boasts: MesAnimType
    get() = mesanim("mesanim.poh_kbd_happy")

private val Dialogue.sulks: MesAnimType
    get() = mesanim("mesanim.poh_kbd_sad")

private val Dialogue.wonders: MesAnimType
    get() = mesanim("mesanim.poh_kbd_quizzical")

private val Dialogue.states: MesAnimType
    get() = mesanim("mesanim.poh_kbd_idle")

internal suspend fun Dialogue.kingBlackDragon(head: MountedHead) {
    if (head.hostName != null) {
        toGuest(head)
        return
    }
    middle(states, "What?")
    val asksAboutRivals =
        choice2(
            "How do you feel about all the more powerful monsters?",
            true,
            "Which of you heads is...",
            false,
        )
    if (asksAboutRivals) rivals() else whichHead()
}

private suspend fun Dialogue.rivals() {
    chatPlayer(quiz, "How do you feel about all the more powerful monsters?")
    left(states, "There are no monsters more powerful than us!")
    middle(boasts, "We're the top monster of all Gielinor!")
    chatPlayer(neutral, "No you're not. The Kalphite Queen is more powerful than you!")
    middle(wonders, "Kalphite Queen? What's that?")
    chatPlayer(neutral, "She's a giant insect who lives in the desert.")
    middle(wonders, "An insect?")
    right(boasts, "Ha ha ha ha!")
    left(boasts, "No insect could be tougher than us! We're the best!")
    chatPlayer(neutral, "No, she's way tougher than you!")
    left(states, "I don't believe it!")
    middle(
        wonders,
        "And even if this Kalphite Queen is real, which I doubt, second best isn't bad, is it?",
    )
    chatPlayer(quiz, "But it's not just the Kalphite Queen. What about the TzTok-Jad?")
    left(states, "Never heard of it!")
    chatPlayer(quiz, "Or the Dagannoth Rex?")
    right(boasts, "You're making it up!")
    chatPlayer(quiz, "Or the Chaos Elemental?")
    middle(
        states,
        "Now then, how do you know you're not just making all these monsters up to demoralise us?",
    )
    chatPlayer(quiz, "All right then, what about me?")
    left(boasts, "Puny human! You're not a fearsome monster!")
    chatPlayer(laugh, "I defeated you, didn't I? So I must be stronger than you!")
    left(sulks, "You got lucky! I'll get you next time!")
    chatPlayer(laugh, "Now that you're just a stuffed head? I don't think so!")
}

private suspend fun Dialogue.whichHead() {
    chatPlayer(quiz, "Which of you heads is...")
    left(boasts, "I am!")
    right(sulks, "Shut up! I am!")
    middle(boasts, "Don't be silly! It's obvious that I am!")
    chatPlayer(laugh, "But you don't even know what I was going to say!")
    middle(
        boasts,
        "It doesn't matter. I'm the strongest, cleverest, and most attractive. Whatever it is, " +
            "I am the most of it!",
    )
    left(wonders, "Just a minute. What if it's something bad?")
    middle(
        states,
        "Good point. What is it you were going to say? Because if it's something good, I'm it, " +
            "but if it's something bad then it's one of these two ugly mugs.",
    )
    chatPlayer(neutral, "I've forgotten what I was going to ask now.")
    right(boasts, "Me! I am!")
    middle(wonders, "What?")
    right(sulks, "Sorry, just said that on reflex.")
}

private suspend fun Dialogue.toGuest(head: MountedHead) {
    chatPlayer(happy, "Hey, ${head.hostName} killed the King Black Dragon!")
    middle(states, "No ${head.hostSubject} didn't!")
    left(
        wonders,
        "What? Oh, ah, no, of course ${head.hostSubject} didn't. We're actually an artificial " +
            "likeness of the King Black Dragon. No one could really kill the King Black Dragon!",
    )
    middle(states, "No! We're - I mean, it's - far too powerful!")
    right(wonders, "What are you talking about? Of course we're the King Black Dragon!")
    middle(sulks, "Shut up, you idiot!")
}

private suspend fun Dialogue.left(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("King Black Dragon (left head)", "npc.poh_mounted_kbd_left", mesanim, text)

private suspend fun Dialogue.middle(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("King Black Dragon (middle head)", "npc.poh_mounted_kbd_middle", mesanim, text)

private suspend fun Dialogue.right(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("King Black Dragon (right head)", "npc.poh_mounted_kbd_right", mesanim, text)

package org.rsmod.content.skills.construction.rooms.heads

import org.rsmod.api.player.dialogue.Dialogue

private val INSULT_TRAITS = listOf("boring", "fat", "hideous", "puny", "smelly", "stupid")
private val INSULT_THINGS = listOf("beetle", "chicken", "egg", "mud", "slime", "worm")
private val INSULT_HABITS = listOf("brained", "eating", "like", "loving", "smelling", "witted")
private val INSULT_NAMES =
    listOf("basilisk", "idiot", "lizard", "mudworm", "slimeball", "weakling")

internal suspend fun Dialogue.basilisk(head: MountedHead) = with(head) {
    say(bored, "What do you want?")
    if (hostName != null) {
        chatPlayer(worried, "Oh, er, nothing!")
        return@with
    }
    val topic =
        choice4(
            "I want to mock you.",
            1,
            "I want to apologise for killing you.",
            2,
            "I just wanted to check that you're okay.",
            3,
            "Nothing.",
            4,
        )
    when (topic) {
        1 -> mock(head)
        2 -> apologise(head)
        3 -> checkOn(head)
        else -> {
            chatPlayer(neutral, "Nothing.")
            say(bored, "Leave me alone.")
        }
    }
}

private suspend fun Dialogue.mock(head: MountedHead) = with(head) {
    chatPlayer(laugh, "I want to mock you.")
    say(bored, "All right. Go on then.")
    val trait = access.random.pick(INSULT_TRAITS)
    val thing = access.random.pick(INSULT_THINGS)
    val habit = access.random.pick(INSULT_HABITS)
    val name = access.random.pick(INSULT_NAMES)
    chatPlayer(laugh, "You're a $trait $thing-$habit $name!")
    say(bored, "I'm going back to sleep.")
}

private suspend fun Dialogue.apologise(head: MountedHead): Unit = with(head) {
    chatPlayer(sad, "I want to apologise for killing you.")
    say(bored, "Go on then.")
    chatPlayer(sad, "I'm, um, very sorry I killed you.")
    say(quiz, "Really sorry?")
    if (!choice2("No, not really!", false, "Yes, really!", true)) {
        chatPlayer(laugh, "No, not really!")
        say(bored, "I don't care.")
        return@with
    }
    chatPlayer(sad, "Yes really!")
    say(quiz, "Really really?")
    if (!choice2("Yes, really really!", true, "Don't push it!", false)) {
        chatPlayer(angry, "Don't push it!")
        say(bored, "I don't care anyway.")
        return@with
    }
    chatPlayer(sad, "Yes, really really!")
    say(bored, "Fat lot of good that does, I'm still dead.")
    val reply =
        choice3(
            "I'm not THAT sorry!",
            1,
            "But will you forgive me?",
            2,
            "I promise not to do it again.",
            3,
        )
    when (reply) {
        1 -> {
            chatPlayer(laugh, "I'm not THAT sorry!")
            say(bored, "I don't care.")
        }
        2 -> {
            chatPlayer(sad, "Will you forgive me?")
            say(neutral, "Of course I'll forgive you!")
            chatPlayer(happy, "Really?")
            say(bored, "No!")
        }
        else -> promise(head)
    }
}

private suspend fun Dialogue.promise(head: MountedHead) = with(head) {
    chatPlayer(sad, "I promise not to do it again.")
    say(bored, "Of couse you won't do it again, you can only kill me once.")
    val sparesOthers =
        choice2(
            "That's why I won't do it again!",
            false,
            "But I won't do it to any other basilisks!",
            true,
        )
    if (!sparesOthers) {
        chatPlayer(laugh, "That's why I won't do it again! There'd be no point!")
        say(bored, "I don't care.")
        return@with
    }
    chatPlayer(sad, "But I won't do it to any other basilisks!")
    say(quiz, "Really?")
    when (choice3("Yes, really!", 1, "No, not really!", 2, "Don't start that again!", 3)) {
        1 -> {
            chatPlayer(happy, "Yes, really!")
            say(neutral, "All right then. Apology accepted. Now leave me alone.")
        }
        2 -> {
            chatPlayer(laugh, "No, not really!")
            say(bored, "I don't care.")
        }
        else -> {
            chatPlayer(angry, "Don't start that again!")
            say(bored, "Leave me alone then.")
        }
    }
}

private suspend fun Dialogue.checkOn(head: MountedHead) = with(head) {
    chatPlayer(quiz, "I just wanted to check that you're okay.")
    say(bored, "Apart from being dead and stuffed and hanging on a wall, you mean?")
    chatPlayer(worried, "Uh... yeah, apart from that are you okay?")
    say(neutral, "Actually there's something blocking my view of the far wall.")
    chatPlayer(confused, "I don't see anything.")
    say(neutral, "Perhaps if you were to move to one side of me.")
    stepAside(head)
    chatPlayer(confused, "I still don't see anything.")
    say(neutral, "Oh, it's moved away. I can see now.")
}

/** Walks along the wall, away from where the head looks. */
private suspend fun Dialogue.stepAside(head: MountedHead) {
    val alongX = head.loc.angleId % 2 == 0
    // UNVERIFIED: to which side
    val aside = if (alongX) player.coords.translateX(-1) else player.coords.translateZ(-1)
    access.playerWalk(aside)
    access.faceLoc(head.loc)
}

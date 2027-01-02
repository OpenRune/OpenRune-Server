package org.rsmod.content.skills.construction.rooms.heads

import org.rsmod.api.player.dialogue.Dialogue

internal suspend fun Dialogue.kurask(head: MountedHead) = with(head) {
    say(angry, "I KILL YOU!!!")
    if (hostName != null) {
        chatPlayer(happy, "No, $hostName kill you!")
        return@with
    }
    chatPlayer(happy, "No, I kill you!")
    say(angry, "UUUHRG! Now I kill you!")
    chatPlayer(laugh, "How are you going to do that? You're just a head on a wall!")
    say(confused, "Uhhhhrrr...")
    val topic =
        choice3(
            "Why are you so violent?",
            1,
            "What do you think about up there?",
            2,
            "I killed you really easily!",
            3,
        )
    when (topic) {
        1 -> violence(head)
        2 -> thoughts(head)
        else -> easyKill(head)
    }
}

private suspend fun Dialogue.violence(head: MountedHead) = with(head) {
    chatPlayer(quiz, "Why are you so violent?")
    say(angry, "You kill me! Uuurgh! That make me angry!")
    val reply =
        choice3(
            "You seemed pretty angry before I killed you!",
            1,
            "I'm sorry I killed you.",
            2,
            "I killed you really easily!",
            3,
        )
    when (reply) {
        1 -> {
            chatPlayer(laugh, "You seemed pretty angry before I killed you!")
            say(laugh, "I like angry!")
        }
        2 -> sorry(head)
        else -> easyKill(head)
    }
}

private suspend fun Dialogue.sorry(head: MountedHead) = with(head) {
    chatPlayer(sad, "I'm sorry I killed you.")
    say(angry, "I hate sorry! Makes me more angry! WANT TO KILL YOU!")
    if (choice2("Please try to calm down!", true, "I'm not really sorry!", false)) {
        chatPlayer(sad, "Please try to calm down!")
        say(angry, "Hate calm! Smash it! Hur hur hur!")
        return@with
    }
    chatPlayer(laugh, "I'm not really sorry!")
    say(angry, "That make me more angry! Uuuurgh!")
    chatPlayer(quiz, "Is there anything that doesn't make you angry?")
    say(angry, "No! I like angry! Hur hur hur!")
}

private suspend fun Dialogue.easyKill(head: MountedHead) = with(head) {
    chatPlayer(laugh, "I killed you really easily!")
    say(angry, "Uhhhhrrr...")
    chatPlayer(
        happy,
        "Yeah! I could kill you again in my sleep! I think I might go off and kill some other " +
            "kurask!",
    )
    say(angry, "Uuuurrrrh! Hate you!")
    chatPlayer(laugh, "What are you going to do about it? Eh? I totally owned you!")
    say(angry, "Hate you hate you hate you!!!")
}

private suspend fun Dialogue.thoughts(head: MountedHead) = with(head) {
    chatPlayer(quiz, "What do you think about up there?")
    say(confused, "Think?")
    chatPlayer(quiz, "You know, what goes through your tiny stuffed head?")
    say(sad, "Little bugs...")
    chatPlayer(shocked, "You have bugs living in you? Eww!")
    say(angry, "Little bugs! Stomp and crush and stomp!")
    val reply =
        choice3(
            "Yeah! Stomp the bugs!",
            1,
            "What have the bugs done to you?",
            2,
            "You can't, you've got no feet!",
            3,
        )
    when (reply) {
        1 -> stomping(head)
        2 -> {
            chatPlayer(quiz, "What have the bugs done to you?")
            say(sad, "Skitter skitter through head noise in ears behind eyes.")
            say(angry, "HATE THEM! Kill kill kill!")
        }
        else -> noFeet(head)
    }
}

private suspend fun Dialogue.stomping(head: MountedHead) = with(head) {
    chatPlayer(happy, "Yeah! Stomp the bugs!")
    say(happy, "Stomp crush splat!")
    say(
        happy,
        "Smash! Destroy! Crunch break tear destroy splunch! Hurt wound kill hit punch stab " +
            "slash kill!",
    )
    val reply =
        choice3(
            "'Splunch'? That's not a word!",
            1,
            "You said 'kill' twice!",
            2,
            "Yeah! Kill smash destroy!",
            3,
        )
    when (reply) {
        1 -> {
            chatPlayer(quiz, "'Splunch'? That's not a word!")
            say(angry, "I HATE WORDS! Kill all words!")
        }
        2 -> {
            chatPlayer(laugh, "You said 'kill' twice!")
            say(laugh, "I like kill! Hur hur hur hur!")
        }
        else -> {
            chatPlayer(laugh, "Yeah! Kill smash destroy!")
            say(laugh, "Kill smash destroy! Hur hur hur!")
        }
    }
}

private suspend fun Dialogue.noFeet(head: MountedHead) = with(head) {
    chatPlayer(laugh, "You can't, you've got no feet!")
    say(sad, "No feet...")
    say(angry, "Hate lack of feet! Stomp lack of feet! Kill crush destroy smash!")
    chatPlayer(laugh, "That makes no sense! You can't destroy the absence of something!")
    say(angry, "Hate requirement to make sense! Smash it kill it destroy kill kill!")
    chatPlayer(
        confused,
        "You can't physically destroy an abstract concept! It's impossible!",
    )
    say(angry, "Hate abstract concepts! Hate impossible! Kill kill kill destroy smash!")
    chatPlayer(bored, "This is getting both surreal and repetitive.")
}

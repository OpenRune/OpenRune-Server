package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.statBase

internal suspend fun Dialogue.checkalBarbarian() {
    when {
        player.bimStage < BimStage.RECRUITING -> checkalUnfriendly()
        player.bimCheckal >= BimCheckal.FLEX_PROMPT -> checkalFlexReminder()
        player.bimCheckal >= BimCheckal.TRAINED -> checkalTrained()
        player.bimCheckal >= BimCheckal.SENT_TO_ATLAS -> checkalReminder()
        else -> checkalRecruit()
    }
}

internal suspend fun Dialogue.checkalJudgesFlex() {
    chatNpc(
        happy,
        "My goodness, those muscles are exquisite. I will definitely help anyone who shows that " +
            "much dedication to their physique.",
    )
    chatPlayer(
        happy,
        "Fantastic! Willow said she'd meet you by the entrance, on the west side of Ice Mountain.",
    )
    npc?.anim("seq.emote_flex")
    chatNpc(happy, "Thank you my friend, I will meet you there.")
    leaveForEntrance(
        BimRecruiting.CHECKAL_FADE,
        "What an exhausting workout. I hope the others aren't as much effort to recruit.",
    ) {
        player.bimCheckal = BimCheckal.RECRUITED
    }
}

internal suspend fun Dialogue.checkalEntrance() {
    chatPlayer(neutral, "Do you think you'll be able to handle all these rocks?")
    chatNpc(
        happy,
        "Should not be a problem. This challenge is easy for a " +
            "${gendered("strongman", "strongwoman")}.",
    )
    chatPlayer(sad, "I wish I could help...")
    chatNpc(
        happy,
        "Do not worry my friend. If you stay dedicated and keep working everyday, you'll be able " +
            "to achieve anything you dream of.",
    )
    chatPlayer(happy, "Thanks Checkal, I will.")
    chatNpc(
        neutral,
        "One last thing - be careful when we go inside. You never know what will happen.",
    )
}

internal suspend fun Dialogue.checkalPostquest() {
    chatNpc(happy, "${player.displayName}, I am so glad to see you are safe.")
    chatPlayer(quiz, "Hello, Checkal. Why didn't you tell me about Willow?")
    chatPlayer(sad, "I thought we were friends...")
    chatNpc(
        sad,
        "I am sorry ${player.displayName}. I do respect you and your love for the muscle. But " +
            "sadly I needed the money. These muscles don't pay the bills on their own.",
    )
    chatPlayer(neutral, "Oh, I understand...")
    chatNpc(
        happy,
        "Please do not let this incident divert you from your path of becoming a " +
            "${gendered("strongman", "strongwoman")}! I truly believe in you.",
    )
}

private suspend fun Dialogue.checkalUnfriendly() {
    mesbox("Checkal stares at you intensely.")
    chatNpc(angry, "You best not be here to start any trouble ${gendered("sir", "miss")}.")
    chatPlayer(neutral, "Wouldn't dream of it.")
}

private suspend fun Dialogue.checkalRecruit() {
    val title = gendered("sir", "miss")
    chatPlayer(
        neutral,
        "Hello there. I'm ${player.displayName} and I'm looking for a man named Checkal.",
    )
    chatNpc(neutral, "That would be me, $title. What can I do for you?")
    chatPlayer(neutral, "I was told to come find you. Willow has found a new digsi...")
    chatNpc(
        angry,
        "Stop right there, $title. You can tell Willow she can do the heavy lifting herself.",
    )
    chatPlayer(quiz, "And why is that?")
    chatNpc(
        angry,
        "Willow does not appreciate the amount of work that goes into building my physique. I " +
            "would not help her lift a shrimp.",
    )
    chatNpc(
        neutral,
        "I take great pride in these muscles and it hurts me to the core to hear such insults!",
    )
    chatPlayer(
        neutral,
        "But we need your help! She's found a new archaeological digsite and needs you to help " +
            "clear the entrance.",
    )
    chatNpc(quiz, "Archaeological digsite? Why is Willow interested in starting a digsite?")
    chatPlayer(
        neutral,
        "She said there could be some ancient ruins, even an untouched hoard of gold and treasure!",
    )
    chatNpc(neutral, "Ah that makes sense. *Sighs* You poor ${gendered("lad", "lass")}...")
    chatPlayer(quiz, "What do you mean?")
    chatNpc(
        neutral,
        "Nothing. Look, I will help you. But first you must prove your strength to me.",
    )
    if (player.statBase("stat.strength") >= MAX_STRENGTH) {
        alreadyStrong()
    } else {
        prettyStrong()
    }
    chatNpc(
        neutral,
        "I would ask you to train with my old friend and trainer, Atlas, one of the strongest " +
            "barbarians I know. You can find him in the hall north of here.",
    )
    chatNpc(neutral, "If you can survive his rigorous training program, I shall offer you my help.")
    player.bimCheckal = BimCheckal.SENT_TO_ATLAS
    chatPlayer(quiz, "How do you know he'll train me?")
    chatNpc(neutral, "Tell him I sent you and he will train you.")
    chatPlayer(neutral, "Alright then, I'll go speak to Atlas. Farewell.")
}

private suspend fun Dialogue.alreadyStrong() {
    chatPlayer(
        happy,
        "Well Checkal, I don't mean to brag, but there are few people in Gielinor stronger than " +
            "me.",
    )
    chatNpc(quiz, "Hmm... I will see about that.")
    chatNpc(neutral, "Yes... you do have tremendous muscle mass.")
    chatNpc(neutral, "Your legs are strong as steel, too.")
    chatNpc(happy, "Well ${player.displayName}, I have to say you are the definition of strength.")
    chatPlayer(happy, "I do try.")
    chatNpc(
        neutral,
        "But a ${gendered("strongman", "strongwoman")} doesn't stop when they reach the top. " +
            "They always push themselves.",
    )
}

private suspend fun Dialogue.prettyStrong() {
    chatPlayer(neutral, "Well that shouldn't be too hard. I'm pretty strong.")
    chatNpc(quiz, "That is true. But are you strong in both body and mind?")
    chatPlayer(quiz, "Uhm... yes?")
    chatNpc(
        neutral,
        "To be a true ${gendered("strongman", "strongwoman")}, you do not just need big muscles. " +
            "No, you must have self control and an unrelenting desire to push yourself to " +
            "become stronger.",
    )
    chatPlayer(sad, "Oh, I'm not sure about that...")
}

private suspend fun Dialogue.checkalReminder() {
    chatPlayer(sad, "I seem to have forgotten where Atlas is. Can you remind me?")
    chatNpc(neutral, "Atlas can be found in the hall to the north of us.")
    chatPlayer(neutral, "Thanks.")
    chatNpc(neutral, "No problem at all.")
}

private suspend fun Dialogue.checkalTrained() {
    chatNpc(neutral, "So have you completed your training session with Atlas?")
    chatPlayer(neutral, "Just about, but it was a real struggle.")
    chatNpc(
        happy,
        "It always is, but I can see you are standing taller and looking stronger already.",
    )
    chatNpc(
        happy,
        "Now, show me your muscles and I will judge if you're ready to receive my help.",
    )
    player.bimCheckal = BimCheckal.FLEX_PROMPT
    mesbox(FLEX_HINT)
}

private suspend fun Dialogue.checkalFlexReminder() {
    chatPlayer(quiz, "What did you want me to do again?")
    chatNpc(neutral, "I want you to prove your strength by showing me your muscles!")
    mesbox(FLEX_HINT)
}

private const val MAX_STRENGTH = 99

private const val FLEX_HINT = "Show your strength by <col=ef1020>flexing</col> your muscles."

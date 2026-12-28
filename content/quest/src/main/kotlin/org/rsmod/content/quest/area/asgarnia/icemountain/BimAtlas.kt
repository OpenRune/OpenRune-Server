package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.content.quest.manager.menu

internal suspend fun Dialogue.atlas(workout: BimWorkout) {
    when {
        player.bimCheckal == BimCheckal.NOT_STARTED -> atlasBusy()
        player.bimCheckal == BimCheckal.SENT_TO_ATLAS -> atlasIntroduction(workout)
        player.bimCheckal == BimCheckal.TRAINING -> {
            chatNpc(neutral, "You're back. Would you like to start that training session now?")
            offerTraining(workout)
        }
        else -> atlasPaidWorkout(workout)
    }
}

private suspend fun Dialogue.atlasBusy() {
    chatNpc(neutral, "What do you want, little ${gendered("man", "woman")}?")
    chatPlayer(neutral, "Nothing. Just though I'd try to strike up a conversation.")
    chatNpc(neutral, "Not now little one, I'm busy.")
    chatPlayer(neutral, "Okay then.")
}

private suspend fun Dialogue.atlasIntroduction(workout: BimWorkout) {
    chatNpc(angry, "What do you want, little ${gendered("man", "woman")}?")
    chatPlayer(
        neutral,
        "I've just come to talk to you. Checkal said you could train me. He said you're the " +
            "strongest barbarian he knows.",
    )
    chatNpc(angry, "Oh did he now? What makes you think I will train you?")
    chatPlayer(worried, "I... Um...")
    chatNpc(angry, "Come on then! Out with it already!")
    chatPlayer(worried, "Well uh, he said he wouldn't...")
    chatNpc(laugh, "I'm just pulling your leg! Any friend of Checkal is a friend of mine.")
    chatPlayer(sad, "Please don't scare me like that.")
    chatNpc(
        neutral,
        "It's a force of habit. It comes with the barbarian lifestyle. But to apologise, I'll " +
            "give you a free lesson!",
    )
    chatPlayer(quiz, "Oh really? How much would this usually cost?")
    chatNpc(neutral, "Around 25,000 coins per session.")
    chatPlayer(shocked, "That's a lot of money!")
    player.bimCheckal = BimCheckal.TRAINING
    chatNpc(
        neutral,
        "No price is too much for a good workout. Are you ready to start your training session?",
    )
    offerTraining(workout)
}

private suspend fun Dialogue.offerTraining(workout: BimWorkout) {
    val train =
        menu(
            "Yes." to true,
            "No." to false,
            title = "Would you like to start your training session?",
        )
    if (train) {
        workout.play(access)
        return
    }
    chatPlayer(neutral, "Not right now, I am a bit busy.")
    chatNpc(neutral, "No problem. Come back when you are ready.")
}

private suspend fun Dialogue.atlasPaidWorkout(workout: BimWorkout) {
    val paidSessions = player.bimWorkoutCount
    if (paidSessions == 0) {
        chatNpc(happy, "Well done, little one. You've proven your worth.")
        chatPlayer(quiz, "Can I do it again?")
        chatNpc(confused, "What? Why?")
        chatPlayer(happy, "It was fun, I'd like to do it again.")
        chatNpc(
            neutral,
            "You're the first person to ask me that ${player.displayName}. I suppose I could " +
                "train you again, but I will have to charge you the full 25,000 coins this time.",
        )
    } else {
        chatNpc(happy, "Back again I see, here for another workout?")
        chatPlayer(happy, "Yes please.")
        chatNpc(
            neutral,
            if (paidSessions == 1) {
                "You must take your training very seriously ${player.displayName}. This is the " +
                    "second time you'll have done this workout and paid full price!"
            } else {
                "You take your training very seriously ${player.displayName}. You know you've " +
                    "done this workout $paidSessions times, are you sure you want to do it again?"
            },
        )
    }
    val pay =
        menu("Yes" to true, "No" to false, title = "Pay Atlas 25,000 coins to train again?")
    if (!pay) {
        return
    }
    chatPlayer(happy, "Let's do this, I'm ready.")
    if (access.inv.count("obj.coins") < WORKOUT_PRICE) {
        chatNpc(
            neutral,
            "Hold it there little one, you don't have enough money to pay for the lesson.",
        )
        chatPlayer(sad, "Oh, sorry I was too excited...")
        chatNpc(neutral, "No worries friend, come back when you can afford the session.")
        return
    }
    chatNpc(happy, "It's not going to be any easier my friend!")
    if (workout.play(access, fee = WORKOUT_PRICE)) {
        chatPlayer(
            neutral,
            "Thanks for that workout. I can see why you normally charge people so much.",
        )
    }
}

private const val WORKOUT_PRICE = 25_000

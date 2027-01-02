package org.rsmod.content.quest.area.alkharid.princealirescue.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player

/** Whether Osman asked for sq'irks, which is what the sorceress's apprentice helps with. */
public var Player.isAfterSqirks: Boolean by boolVarBit("varbit.osman_want_pomes")
    private set

internal suspend fun Dialogue.offerSqirkTalk() {
    val opening = if (player.isAfterSqirks) ABOUT_SQIRKS else OFFER_HELP
    val talk = menu(opening to true, "I need to go." to false)
    when {
        !talk -> {
            chatPlayer(neutral, "I need to go.")
            chatNpc(shifty, "Until next time.")
        }
        SorceressGardenRow.all().any { it.juice.internalName in player.inv } -> handInJuice()
        else -> {
            // UNVERIFIED: that Osman takes questions right after an offer of help.
            chatPlayer(if (player.isAfterSqirks) neutral else quiz, opening)
            answerQuestions()
        }
    }
}

private suspend fun Dialogue.handInJuice() {
    chatPlayer(happy, "I have some sq'irk juice for you.")
    var experience = 0
    for (garden in SorceressGardenRow.all()) {
        val juice = garden.juice.internalName
        val glasses = player.inv.count(juice)
        if (glasses > 0 && access.invDel(player.inv, juice, glasses).success) {
            experience += glasses * garden.juiceXp
        }
    }
    TrainingXpSource.note(access.player, "thieving:osman_sqirks")
    access.statAdvance("stat.thieving", experience.toDouble())
    mesbox(
        "Osman imparts some Thieving advice to you ($experience Thieving experience points) as a " +
            "reward for the sq'irk juice.",
    )
    chatNpc(
        happy,
        "Thank you very much ${player.displayName}. If you get some more sq'irks be sure to come " +
            "back.",
    )
    chatPlayer(happy, "I will. It's been a pleasure doing business with you.")
}

private suspend fun Dialogue.answerQuestions() {
    do {
        val answer =
            menu(
                "Where do I get sq'irks?" to Question.Where,
                "Why can't you get the sq'irks yourself?" to Question.Why,
                "How should I squeeze the fruit?" to Question.How,
                "Is there a reward for getting these sq'irks?" to Question.Reward,
                "What's so good about sq'irk juice then?" to Question.Juice,
            )
        when (answer) {
            Question.Where -> tellAboutSorceress()
            Question.Why -> tellAboutFallingOut()
            Question.How -> tellHowToSqueeze()
            Question.Reward -> tellAboutReward()
            Question.Juice -> tellAboutJuice()
        }
        val another = menu(ANOTHER_QUESTION to true, THANKS to false)
        chatPlayer(if (another) quiz else happy, if (another) ANOTHER_QUESTION else THANKS)
        if (another) chatNpc(shifty, "What would you like to know?")
    } while (another)
}

private suspend fun Dialogue.tellAboutSorceress() {
    chatPlayer(quiz, "Where am I meant to find sq'irks?")
    chatNpc(
        shifty,
        "There is a sorceress near the south-eastern edge of Al Kharid who grows them. Once upon " +
            "a time, we considered each other friends.",
    )
    chatPlayer(quiz, "What happened?")
    chatNpc(shifty, "We fell out, and now she won't give me any more fruit.")
    chatPlayer(quiz, "So all I have to do is ask her for some fruit for you?")
    chatNpc(
        shifty,
        "I doubt it will be that easy. She is not renowned for her generosity and is very " +
            "secretive about her garden's location.",
    )
    chatPlayer(happy, "Oh come on, it should be easy enough to find.")
    chatNpc(
        shifty,
        "Her garden has remained hidden even to me - the chief spy of Al Kharid. I believe her " +
            "garden must be hidden by magical means.",
    )
    chatPlayer(
        quiz,
        "This should be an interesting task. How many sq'irks do you want?",
    )
    player.isAfterSqirks = true
    chatNpc(
        shifty,
        "I'll reward you for as many as you can get your hands on, but could you please squeeze " +
            "the fruit into a glass first?",
    )
}

private suspend fun Dialogue.tellAboutFallingOut() {
    chatPlayer(quiz, "Why can't you get the sq'irks yourself?")
    chatNpc(
        shifty,
        "I may have mentioned that I had a falling out with the Sorceress. Well, unsurprisingly, " +
            "she refuses to give me any more of her garden's produce.",
    )
}

private suspend fun Dialogue.tellHowToSqueeze() {
    chatPlayer(quiz, "How should I squeeze the fruit?")
    chatNpc(
        shifty,
        "Use a pestle and mortar to squeeze the sq'irks. Make sure you have an empty glass with " +
            "you to collect the juice.",
    )
}

private suspend fun Dialogue.tellAboutReward() {
    chatPlayer(quiz, "Is there a reward for getting these sq'irks?")
    chatNpc(
        shifty,
        "Of course there is. I am a generous man. I'll teach you the art of Thieving for your " +
            "troubles.",
    )
    chatPlayer(quiz, "How much training will you give?")
    chatNpc(
        shifty,
        "That depends on the quantity and ripeness of the sq'irks you put into the juice.",
    )
    chatPlayer(happy, "That sounds fair enough.")
}

private suspend fun Dialogue.tellAboutJuice() {
    chatPlayer(quiz, "What's so good about sq'irk juice then?")
    chatNpc(
        happy,
        "Ah it's sweet, sweet nectar for a thief or spy; it makes light fingers lighter, fleet " +
            "feet flightier and comes in four different colours for those who are easily amused.",
    )
    mesbox("Osman starts salivating at the thought of sq'irk juice.")
    chatPlayer(quiz, "It wouldn't have addictive properties, would it?")
    chatNpc(
        shifty,
        "It only holds power over those with poor self-control, something which I have an " +
            "abundance of.",
    )
    chatPlayer(neutral, "I see.")
}

private enum class Question {
    Where,
    Why,
    How,
    Reward,
    Juice,
}

private const val OFFER_HELP = "Is there anything I can help you with?"
private const val ABOUT_SQIRKS = "I'd like to talk about sq'irks."
private const val ANOTHER_QUESTION = "I've another question about sq'irks."
private const val THANKS = "Thanks for the information."

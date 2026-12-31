package org.rsmod.content.quest.area.kourend.depthsofdespair

import org.rsmod.api.player.dialogue.Dialogue

/** Why Artur is after the Accord, which he explains in the caves as well as back home. */
internal suspend fun Dialogue.discussAccord(farewell: String) {
    chatPlayer(quiz, "But that was a long time ago. Why does it matter now?")
    chatNpc(
        neutral,
        "Because I think it's time for another golden age. The Kourend Council, like the Council " +
            "of Elders before them, have failed to do a good job in running this kingdom.",
    )
    chatPlayer(quiz, "And you think the five houses would do a better job?")
    chatNpc(neutral, "Exactly.")
    if (choice2(COUNCIL_QUESTION, false, farewell, true)) {
        chatPlayer(neutral, farewell)
        return
    }
    chatPlayer(quiz, COUNCIL_QUESTION)
    chatNpc(neutral, "More crime. Fewer homes. More illness. Loss of jobs. The list goes on.")
    chatPlayer(
        quiz,
        "But aren't the five houses partially to blame as well? They rule the cities.",
    )
    chatNpc(
        neutral,
        "The Council sets the laws and the Council sets the budgets. We have to do as they say, " +
            "just like everyone else.",
    )
    chatPlayer(neutral, "Hmmm, fair enough. Anyway, we'd better get off.")
}

internal const val GOLDEN_AGE =
    "The signing of the Accord marked the start of a golden age. Once the Royal Lords replaced " +
        "the Council of Elders, Kourend prospered like never before."

private const val COUNCIL_QUESTION = "What makes you say the Council have done a bad job?"

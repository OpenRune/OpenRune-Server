package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.BARK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_BARK_GIVEN
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TRANSLATED
import org.rsmod.content.quest.manager.menu

/** The player's reading of Hazelmere's message, one sentence out of five lists at a time. */
class GrandTreeTranslation
@Inject
constructor(private val tree: GrandTreeQuest, private val objRepo: ObjRepository) {
    suspend fun Dialogue.hearTranslation() {
        chatPlayer(neutral, "Hello again, your highness.")
        chatNpc(neutral, "Hello Traveller, did you speak to Hazelmere?")
        chatPlayer(neutral, "Yes! I managed to find him.")
        chatNpc(quiz, "Do you understand what he said?")
        val ready = menu("I think so!" to true, "No, I need to go back." to false)
        if (!ready) {
            replaceBark()
            return
        }
        chatPlayer(happy, "I think so!")
        chatNpc(quiz, "So what did he say?")
        if (!recite()) {
            chatNpc(
                neutral,
                "Wait a minute! That doesn't sound like Hazelmere! Are you sure you translated " +
                    "correctly?",
            )
            chatPlayer(neutral, "Erm...I think so.")
            chatNpc(
                sad,
                "I'm sorry Traveller but this is no good. The translation must be perfect or the " +
                    "information's no use. Please come back when you know exactly what Hazelmere " +
                    "said.",
            )
            return
        }
        chatNpc(
            sad,
            "Of course! I should've known! Someone must've forged my royal seal. Hazelmere thought " +
                "I sent him for the Daconia stones!",
        )
        chatPlayer(quiz, "What are Daconia stones?")
        chatNpc(
            neutral,
            "Hazelmere created the Daconia stones. They are a safety measure, in case the tree " +
                "grew out of control. They're the only thing that can kill the tree.",
        )
        chatNpc(shocked, "This is terrible! The stones must be recovered!")
        chatPlayer(neutral, "Can I help?")
        tree.advance(access, STAGE_BARK_GIVEN, STAGE_TRANSLATED)
        chatNpc(
            neutral,
            "First I must warn the tree guardians. Please, could you tell the chief tree guardian " +
                "Glough. He lives in a tree house just in front of the Grand Tree.",
        )
        chatNpc(
            neutral,
            "If he's not there he will be at his girlfriend Anita's place. Meet me back here once " +
                "you've told him.",
        )
        chatPlayer(neutral, "OK! I'll be back soon.")
    }

    private suspend fun Dialogue.replaceBark() {
        chatPlayer(sad, "I've lost the bark sample.")
        chatNpc(neutral, "Here's another sample, hang on to it this time!")
        if (!GrandTreeItems.owns(player, BARK)) access.invAddOrDrop(objRepo, BARK)
        chatNpc(neutral, "Time is of the essence Traveller!")
    }

    /** The true sentences are only on offer while every answer before them was right. */
    private suspend fun Dialogue.recite(): Boolean {
        var correct = true
        for (question in QUESTIONS) {
            val options = if (correct) question.options else question.optionsOnceWrong
            val picked = menu(options.map { it.option to it })
            picked.spoken?.let { chatPlayer(neutral, it) }
            correct = correct && picked === question.right
        }
        return correct
    }

    private class Answer(val option: String, val spoken: String? = option)

    private class Question(
        val right: Answer,
        val options: List<Answer>,
        val optionsOnceWrong: List<Answer> = options,
    )

    private companion object {
        val NONE_OF_THESE = Answer("None of the above.", spoken = null)
        val KINGS_SEAL = Answer("A man came to me with the King's seal.")
        val GAVE_ROCKS = Answer("I gave the man Daconia rocks.")
        val KILL_THE_TREE = Answer("And Daconia rocks will kill the tree!")

        val MOVE_QUICKLY = Answer("Time is of the essence! We must move quickly.")
        val SEND_RUNNER =
            Answer(
                "There is no need for haste, just send a runner.",
                spoken = "There is no need for haste.",
            )
        val ACT_NOW =
            Answer(
                "You must act now, or we will all die!",
                spoken = "You must act now or we will all die!",
            )
        val USE_FORCE = Answer("You must use force!")
        val USE_MILK =
            Answer(
                "Use a bucket of milk from a scared cow.",
                spoken = "Use a bucket of milk from a sacred cow.",
            )
        val TAKE_BANANA = Answer("Take this banana to him, he will understand.")
        val THIRD_NIGHT = Answer("All with be fine on the third night.")
        val SECOND_NIGHT = Answer("You must wait till the second night.")
        val NO_HELP = Answer("Nothing will help us now!")

        val QUESTIONS =
            listOf(
                Question(
                    right = NONE_OF_THESE,
                    options =
                        listOf(
                            Answer("King Narnode must be stopped, he is a madman!"),
                            Answer("Praise be to the great Zamorak!"),
                            Answer("Do you have any bread? I do like bread."),
                            Answer("The time has come to attack!"),
                            NONE_OF_THESE,
                        ),
                ),
                Question(
                    right = NONE_OF_THESE,
                    options =
                        listOf(
                            Answer("The tree is fine, you have nothing to fear."),
                            Answer("You must come and see me!"),
                            Answer("The tree needs watering as there has been drought."),
                            Answer("Grave danger lies ahead, only the bravest will linger."),
                            NONE_OF_THESE,
                        ),
                ),
                Question(
                    right = KINGS_SEAL,
                    options = listOf(MOVE_QUICKLY, KINGS_SEAL, SEND_RUNNER, ACT_NOW, NONE_OF_THESE),
                    optionsOnceWrong =
                        listOf(
                            MOVE_QUICKLY,
                            SEND_RUNNER,
                            ACT_NOW,
                            Answer("Time passes us by."),
                            NONE_OF_THESE,
                        ),
                ),
                Question(
                    right = GAVE_ROCKS,
                    options = listOf(GAVE_ROCKS, USE_FORCE, USE_MILK, TAKE_BANANA, NONE_OF_THESE),
                    optionsOnceWrong =
                        listOf(
                            USE_FORCE,
                            USE_MILK,
                            TAKE_BANANA,
                            Answer("Only Adamantite is any use."),
                            NONE_OF_THESE,
                        ),
                ),
                Question(
                    right = KILL_THE_TREE,
                    options = listOf(THIRD_NIGHT, SECOND_NIGHT, NO_HELP, KILL_THE_TREE),
                    optionsOnceWrong =
                        listOf(
                            THIRD_NIGHT,
                            SECOND_NIGHT,
                            NO_HELP,
                            Answer("The tree will die in five days!"),
                        ),
                ),
            )
    }
}

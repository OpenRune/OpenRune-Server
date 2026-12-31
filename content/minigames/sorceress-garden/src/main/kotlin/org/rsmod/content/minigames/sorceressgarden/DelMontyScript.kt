package org.rsmod.content.minigames.sorceressgarden

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.other.pets.cats.CatDialogue
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DelMontyScript @Inject constructor(private val cats: CatDialogue) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.100_osman_cat") {
            startDialogue(it.npc) { if (cats.catspeak(player)) talk() else hiss() }
        }
    }

    private suspend fun Dialogue.hiss() {
        chatPlayer(happy, "Hey kitty!")
        chatNpc(angry, "Hiss!")
    }

    private suspend fun Dialogue.talk() {
        chatNpc(quiz, "Hello, no-fur. What are you doing in my mistress's garden?")
        val answer =
            menu(
                "Looking for sq'irks." to Purpose.Sqirks,
                "Talking to cats." to Purpose.Cats,
                "Nothing much." to Purpose.Nothing,
            )
        when (answer) {
            Purpose.Sqirks -> lookForSqirks()
            Purpose.Cats -> talkToCats()
            Purpose.Nothing -> {
                chatPlayer(neutral, "Nothing much.")
                chatNpc(bored, "Yawn! Nice talking to you then, no-fur.")
            }
        }
    }

    private suspend fun Dialogue.lookForSqirks() {
        chatPlayer(neutral, "Looking for sq'irks.")
        chatNpc(
            happy,
            "If it's sq'irks you're after then you've come to the right place. We've got four " +
                "seasons' worth of them.",
        )
        chatPlayer(quiz, "I've a couple of questions.")
        chatNpc(happy, "I'd be happy to help a friend of the feline.")
        chatPlayer(confused, "What do you mean?")
        chatNpc(
            neutral,
            "The Sphinx gave you that amulet, so she must hold you in high regard.",
        )
        chatPlayer(
            confused,
            "If I remember correctly, it was the High Priest of Sophanem who gave it to me.",
        )
        chatNpc(
            neutral,
            "He and the Sphinx are as thick as thieves, but regardless, I think you've a bit of a " +
                "cat feel about you.",
        )
        chatNpc(quiz, "Now what are these questions?")
        askQuestions(
            "What are the creatures inside the gardens?" to { askAboutElementals() },
            "How do you get into the seasonal gardens?" to { askAboutGates() },
            "How is it that the gardens are in different seasons?" to { askAboutSeasons() },
            "How do I get out of here?" to { askAboutExit() },
        )
    }

    private suspend fun Dialogue.talkToCats() {
        chatPlayer(happy, "Talking to cats.")
        chatNpc(happy, "A noble and rewarding past-time.")
        askQuestions(
            "How did you get here?" to { askAboutArrival() },
            "What are you doing here?" to { askAboutCravings() },
            "Who are you?" to { askAboutName() },
        )
    }

    private suspend fun Dialogue.askQuestions(
        vararg questions: Pair<String, suspend Dialogue.() -> Unit>
    ) {
        do {
            val (question, answer) = menu(questions.map { it.first to it })
            chatPlayer(quiz, question)
            answer()
            val another = menu(ANOTHER_QUESTION to true, THANKS to false)
            chatPlayer(happy, if (another) ANOTHER_QUESTION else THANKS)
        } while (another)
    }

    private suspend fun Dialogue.askAboutElementals() {
        chatNpc(quiz, "Oh, you mean the gardeners?")
        chatPlayer(confused, "The strange, floaty creatures.")
        chatNpc(
            neutral,
            "Yes, the gardeners. Don't let them see you or they'll teleport you out here. They're " +
                "very protective of their crops.",
        )
    }

    private suspend fun Dialogue.askAboutGates() {
        chatNpc(
            neutral,
            "I get in through gaps in the hedge. You are a little too big to squeeze through. I " +
                "think you'll have to use the gates.",
        )
        chatNpc(
            neutral,
            "I think the gates are locked, so you'll have to have good Thieving skills to get in.",
        )
    }

    private suspend fun Dialogue.askAboutSeasons() {
        chatNpc(quiz, "How did you get here?")
        chatPlayer(quiz, "Magic?")
        chatNpc(
            happy,
            "Exactly. The Sorceress likes to have a good supply of in-season sq'irks and herbs at " +
                "all times.",
        )
    }

    private suspend fun Dialogue.askAboutExit() {
        chatNpc(neutral, "Take a drink from the fountain.")
    }

    private suspend fun Dialogue.askAboutArrival() {
        chatNpc(
            neutral,
            "Every time I play with spiders in the Sorceress's house, her silly apprentice " +
                "completely freaks out and teleports me here!",
        )
        chatPlayer(quiz, "So you've been stuck here since?")
        chatNpc(happy, "No, silly! I drink from the fountain whenever I want to leave.")
    }

    // TODO: players who completed Beneath Cursed Sands mention Selim.
    private suspend fun Dialogue.askAboutCravings() {
        chatNpc(
            confused,
            "I get this strange urge for sq'irks. It's quite peculiar. I think I may be addicted.",
        )
        chatPlayer(neutral, "I think I know someone else who may be in a similar position.")
        chatNpc(quiz, "Don't tell me. Osman, right?")
        chatPlayer(quiz, "You know him too?")
        chatNpc(
            neutral,
            "Oh, he used to come here all the time. Then one day, he just stopped.",
        )
    }

    private suspend fun Dialogue.askAboutName() {
        chatNpc(happy, "Del-Monty the cat, at your service.")
        chatPlayer(
            quiz,
            "Are you a famous adventurer who was turned into a cat by a vindictive mage?",
        )
        chatNpc(
            happy,
            "No; as I said, I'm Del-Monty the cat, connoisseur of exotic fruits.",
        )
        chatPlayer(quiz, "In that case, can you tell me anything about sq'irks?")
        chatNpc(
            happy,
            "But of course! Their juice is an excellent source of energy for runners, and in the " +
                "riper varieties they are known to heighten one's Thieving abilities.",
        )
    }

    private enum class Purpose {
        Sqirks,
        Cats,
        Nothing,
    }

    private companion object {
        const val ANOTHER_QUESTION = "Thanks, I have another question though."
        const val THANKS = "Thanks for your help."
    }
}

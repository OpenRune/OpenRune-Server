package org.rsmod.content.quest.area.kourend.taleoftherighteous

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_FIND_LORD
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_MESSAGE_FOUND
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PhileasRimor @Inject constructor(private val quest: TaleOfTheRighteousQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.phileas_rimor_visible") { startDialogue(it.npc) { phileas() } }
    }

    private suspend fun Dialogue.phileas() {
        chatPlayer(happy, "Good day.")
        val stage = quest.stage(player)
        if (stage == 0) {
            greetVisitor()
            return
        }
        chatNpc(quiz, "Hello again. How is your quest going?")
        when (stage) {
            in STAGE_STARTED until STAGE_MESSAGE_FOUND -> {
                chatPlayer(neutral, "I haven't actually started yet.")
                chatNpc(
                    neutral,
                    "Well you need to find out more about that expedition. The Library " +
                        "Historical Archive should have records on it. Talk to Archeio in the " +
                        "Arceuus Library. He can take you there.",
                )
            }
            STAGE_MESSAGE_FOUND -> reportMessage()
            STAGE_FIND_LORD -> {
                chatPlayer(neutral, "I still need to talk to Lord Shayzien.")
                chatNpc(
                    neutral,
                    "Well you'll find him in the War Tent in the Shayzien Encampment to the north.",
                )
            }
            // UNVERIFIED: what they say while the player is on the expedition.
            else -> chatPlayer(neutral, "I'm still retracing the route of the expedition.")
        }
    }

    private suspend fun Dialogue.greetVisitor() {
        chatNpc(
            neutral,
            "Hello there. Not very often I get visitors. What brings you here?",
        )
        when (choice3(WHO_ARE_YOU, 1, NEED_HELP, 2, "Nothing.", 3)) {
            1 -> {
                chatPlayer(quiz, WHO_ARE_YOU)
                chatNpc(
                    neutral,
                    "The name's Phileas Rimor. I was once a soldier in the Shayzien Army but now " +
                        "I'm retired.",
                )
                offerHelp()
            }
            2 -> offerHelp()
            else -> {
                chatPlayer(neutral, "Nothing.")
                chatNpc(neutral, "Oh, okay then.")
            }
        }
    }

    private suspend fun Dialogue.offerHelp() {
        chatPlayer(quiz, NEED_HELP)
        if (!quest.meetsRequirements(player)) {
            chatNpc(neutral, "I'm fine thank you. Thanks for asking though.")
            mesbox(
                "You do not meet all of the requirements to start the Tale of the Righteous quest."
            )
            return
        }
        tellStory()
        if (!startQuestPrompt(quest.quest)) {
            chatPlayer(neutral, "I've got other things to do.")
            chatNpc(sad, "Oh, okay then.")
            return
        }
        chatPlayer(quiz, "What do you need?")
        quest.start(access)
        chatNpc(
            neutral,
            "We need to find out more about that expedition. The Library Historical Archive " +
                "should have records on it. Talk to Archeio in the Arceuus Library. He can take " +
                "you there.",
        )
        chatPlayer(neutral, "That doesn't sound too hard. Leave it with me.")
    }

    private suspend fun Dialogue.tellStory() {
        chatNpc(neutral, "Well let me think...")
        chatNpc(neutral, "You know, there is something I wouldn't mind some help with.")
        chatPlayer(quiz, "Great! What is it?")
        chatNpc(
            neutral,
            "When I was a boy, my grandfather would tell me the story of my ancestor, Magnus " +
                "Rimor. He was a great explorer who lived a thousand years ago.",
        )
        chatNpc(
            neutral,
            "One day, Magnus was approached by none other than King Shayzien VII himself. The " +
                "King asked him to lead an expedition to explore Mount Quidamortem in the Kebos " +
                "Lowlands.",
        )
        chatNpc(
            sad,
            "Alas, according to records, the party never returned and were declared to have " +
                "perished in the field.",
        )
        chatPlayer(quiz, "That's very interesting and all but why are you telling me this?")
        chatNpc(
            neutral,
            "A few days ago, I received a parcel. There was no name on it and I never saw the " +
                "person that delivered it. Inside, I found something truly fascinating.",
        )
        chatPlayer(quiz, "What was it?")
        chatNpc(
            neutral,
            "There was an old journal, along with a note. The note claims that the journal was " +
                "stolen from the Tower of Magic during the uprising against Xeric.",
        )
        chatNpc(
            neutral,
            "But that's not all. Apparently the journal was written by King Shayzien VII himself!",
        )
        chatPlayer(
            confused,
            "Again, really great and all but I still don't see where I come into this.",
        )
        chatNpc(
            neutral,
            "Most of the journal is illegible but I've still managed to find a few readable " +
                "extracts. Listen to this one...",
        )
        chatNpc(
            neutral,
            "'Quidamortem's creatures are compatible. The experimentation is proving successful " +
                "and we will soon be ready to mass produce.'",
        )
        chatPlayer(quiz, "So?")
        chatNpc(
            quiz,
            "That extract had a date in the 37th decade but the expedition was declared a " +
                "failure in the 36th decade! If the expedition truly was a failure, why was the " +
                "King writing about Quidamortem years later?",
        )
        chatPlayer(neutral, "Maybe there was another expedition.")
        chatNpc(
            neutral,
            "Maybe. Or maybe someone wasn't telling the truth about that expedition. Regardless, " +
                "I must find out what really happened. Can you help me?",
        )
    }

    private suspend fun Dialogue.reportMessage() {
        chatPlayer(
            neutral,
            "So I went to the Library Historical Archive. I found out that King Shayzien VII " +
                "ordered the construction of a prison there around the time the expedition was " +
                "taking place.",
        )
        chatPlayer(
            neutral,
            "I investigated the prison and in one of the cells I found a strange message.",
        )
        chatNpc(quiz, "What did it say?")
        chatPlayer(neutral, LIZARD_MESSAGE)
        chatNpc(
            shocked,
            "Lizards on the mountain? So it was true! Someone did return from that expedition! " +
                "Do you think it was Magnus?",
        )
        chatPlayer(neutral, "Impossible to say I'm afraid.")
        chatNpc(sad, "That's a shame. I would have liked to have known what happened to him.")
        chatNpc(
            neutral,
            "That's one to dwell on later though. For now, we need to work out our next steps.",
        )
        chatPlayer(quiz, "Next steps?")
        chatNpc(
            happy,
            "Absolutely. We now know for sure that someone returned from that expedition, but we " +
                "still don't really know why. We need to find out.",
        )
        chatPlayer(
            quiz,
            "But why does it matter? This all happened a thousand years ago. Anyone involved is " +
                "long dead now.",
        )
        chatNpc(
            angry,
            "That doesn't mean it doesn't matter! This isn't just the chance to discover the " +
                "truth about my ancestor. We also have the chance to expose the treachery of a " +
                "former king!",
        )
        chatPlayer(
            quiz,
            "Okay, I see you feel strongly about this. What do you need me to do?",
        )
        chatNpc(
            neutral,
            "If we're to find out what happened on that expedition, we're going to have to " +
                "retrace its route. And by we, I mean you.",
        )
        chatPlayer(sad, "Yeah, I had a feeling that would be the case.")
        quest.advance(player, STAGE_FIND_LORD)
        chatNpc(
            neutral,
            "First things first, you'll need to talk to Lord Shayzien. He's ordered that any " +
                "research work done on the mountain be approved by him first. You'll find him in " +
                "the War Tent in the Shayzien Encampment to the",
        )
        chatNpc(neutral, "north.")
        chatPlayer(neutral, "I guess I'll be on my way then.")
    }

    companion object {
        const val LIZARD_MESSAGE =
            "'Lizards on the mountain. Do not trust the King. The Altar is a lie.'"
        private const val WHO_ARE_YOU = "Who are you?"
        private const val NEED_HELP = "Do you need help with anything?"
    }
}

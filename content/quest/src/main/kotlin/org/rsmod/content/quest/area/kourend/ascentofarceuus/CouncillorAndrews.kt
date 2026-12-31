package org.rsmod.content.quest.area.kourend.ascentofarceuus

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_COUNCIL_REFUSED
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CouncillorAndrews @Inject constructor(private val quest: AscentOfArceuusQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.zeah_head_councillor_vis") { startDialogue(it.npc) { andrews() } }
    }

    private suspend fun Dialogue.andrews() {
        chatPlayer(happy, "Hi there.")
        chatNpc(happy, "Good day to you.")
        while (true) {
            val stage = quest.stage(player)
            val topics = buildList {
                add(WHO to 1)
                // UNVERIFIED: until which step he can be asked about the death.
                if (stage in STAGE_STARTED until STAGE_COMPLETE) add(DEATH to 2)
                add(COUNCIL to 3)
                add(GOODBYE to 4)
            }
            when (menu(topics)) {
                1 -> {
                    chatPlayer(quiz, WHO)
                    chatNpc(
                        neutral,
                        "My name is David Andrews. I'm the Head Councillor of the Kourend Council.",
                    )
                    continue
                }
                2 -> if (stage == STAGE_STARTED) reportDeath() else refuseAgain()
                3 -> describeCouncil()
                4 -> {
                    chatPlayer(neutral, GOODBYE)
                    chatNpc(neutral, "Good day citizen.")
                }
            }
            return
        }
    }

    private suspend fun Dialogue.reportDeath() {
        chatPlayer(neutral, DEATH)
        chatNpc(
            confused,
            "A death? Well that doesn't seem right. The people of Arceuus don't just die. They " +
                "can't.",
        )
        chatPlayer(
            neutral,
            "I've seen it with my own eyes. A citizen of Arceuus has fallen. What should we do?",
        )
        chatNpc(
            confused,
            "Well I don't really know what we can do. The Arceuus family have chosen to keep " +
                "their knowledge secret from the rest of us. We have no expertise in this area.",
        )
        chatPlayer(quiz, "So you'll do nothing?")
        quest.advance(player, STAGE_COUNCIL_REFUSED)
        chatNpc(
            neutral,
            "If I could do something, I would. However, I'm afraid this is out of our hands.",
        )
        chatPlayer(neutral, "I see. I suppose I'd better tell Mori.")
    }

    private suspend fun Dialogue.refuseAgain() {
        chatPlayer(neutral, DEATH)
        chatNpc(neutral, "I'm sorry, but as I already told you, we can't help.")
    }

    private suspend fun Dialogue.describeCouncil() {
        chatPlayer(quiz, COUNCIL)
        chatNpc(
            neutral,
            "Kourend's last King, Kharedst IV, had only one child when he died. She was too " +
                "young to take the throne, so the Kourend Council was formed to look after " +
                "things until she came of age.",
        )
        chatNpc(
            neutral,
            "Alas, she was very close to her father and his sudden death drove her to insanity. " +
                "With no suitable ruler, the Kourend Council was made permanent.",
        )
        chatPlayer(quiz, "How is the Council structured?")
        chatNpc(
            neutral,
            "The Kourend Council is made up of four councillors. Every four years there is an " +
                "election for the people to decide who the councillors should be.",
        )
        chatNpc(
            neutral,
            "One of the councillors holds the position of Head Councillor and this rotates every " +
                "year. I am the current Head Councillor.",
        )
        if (QuestRequirements.hasCompleted(player, "quest_queenofthieves")) {
            chatNpc(
                neutral,
                "The other councillors are Councillor Unkar and Councillor Orson. The fourth " +
                    "seat on the Council is currently vacent after the recent arrest of " +
                    "Councillor Hughes.",
            )
        } else {
            chatNpc(
                neutral,
                "The other councillors are Councillor Hughes, Councillor Unkar and Councillor " +
                    "Orson.",
            )
        }
        chatPlayer(quiz, "So where do the five houses fit in?")
        chatNpc(
            neutral,
            "The five houses of Kourend each have their own leader who rules over their city. " +
                "The leaders of the individual houses must enforce and obey the laws set out by " +
                "the Kourend Council, but can otherwise rule as they see fit.",
        )
        chatNpc(neutral, "I hope that helps.")
        chatPlayer(happy, "Yes, thank you.")
    }

    private companion object {
        const val WHO = "Who are you?"
        const val DEATH = "There's been a death in Arceuus."
        const val COUNCIL = "Tell me about the Kourend Council."
        const val GOODBYE = "Time for me to go."
    }
}

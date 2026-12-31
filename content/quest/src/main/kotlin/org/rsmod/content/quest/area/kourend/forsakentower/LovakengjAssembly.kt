package org.rsmod.content.quest.area.kourend.forsakentower

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_FIND_UNDOR
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_HAMMER_GIVEN
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LovakengjAssembly @Inject constructor(private val quest: ForsakenTowerQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(LADY) { startDialogue(it.npc) { ladyLovakengj() } }
        onOpNpc1(COUNCILLOR) { startDialogue(it.npc) { councillorUnkar() } }
        onOpNpc1(JORRA) {
            startDialogue(it.npc) {
                jorraSays("Can't stop to talk human. Lady Lovakengj might need me.")
            }
        }
    }

    private suspend fun Dialogue.ladyLovakengj() {
        when (quest.stage(player)) {
            0 -> interruptCouncil()
            STAGE_STARTED -> explainJob()
            // UNVERIFIED: what Lady Lovakengj says while the job is not done.
            in STAGE_FIND_UNDOR until STAGE_HAMMER_GIVEN -> {
                ladySays(confused, LOST)
                repeatJob()
            }
            STAGE_HAMMER_GIVEN -> reportBack()
            else -> greetHuman()
        }
    }

    // UNVERIFIED: that Councillor Unkar can also start the quest and take the report.
    private suspend fun Dialogue.councillorUnkar() {
        when (quest.stage(player)) {
            0 -> interruptCouncil()
            STAGE_STARTED -> explainJob()
            in STAGE_FIND_UNDOR until STAGE_HAMMER_GIVEN -> repeatJob()
            STAGE_HAMMER_GIVEN -> reportBack()
            else -> {
                unkarSays(
                    happy,
                    "Thank you for helping to repair the Doors of Dinh. Kourend is a safer " +
                        "place because of you.",
                )
                askCouncillor()
            }
        }
    }

    private suspend fun Dialogue.interruptCouncil() {
        unkarSays(neutral, "...and he says that it's of the greatest urgency.")
        ladySays(quiz, "Greatest urgency? I don't like urgency. This is quite simply not on.")
        chatPlayer(happy, "Hiya!")
        ladySays(quiz, "Who is this human, Councillor Unkar? What are they doing here?")
        if (!quest.meetsRequirements(player)) {
            unkarSays(neutral, "I'm afraid I don't know.")
            ladySays(confused, "Oh. Could you make them go away?")
            unkarSays(
                neutral,
                "Sorry human. We're currently engaging in important official business. You'll " +
                    "need to come back another time.",
            )
            return
        }
        unkarSays(
            neutral,
            "This is ${player.displayName}. They've been helping out in Lovakengj recently.",
        )
        ladySays(confused, "Well I've never heard of them. What do they want?")
        unkarSays(quiz, "What do you want human?")
        if (startQuestPrompt(quest.quest)) offerHelp() else wantNothing()
    }

    private suspend fun Dialogue.wantNothing() {
        chatPlayer(neutral, "Nothing.")
        unkarSays(neutral, "They don't want anything.")
        ladySays(confused, "Oh. Could you make them go away then?")
        unkarSays(
            neutral,
            "Sorry human. We're currently engaging in important official business. If you don't " +
                "have anything of importance to say, you'll need to come back another time.",
        )
    }

    private suspend fun Dialogue.offerHelp() {
        chatPlayer(neutral, "I'm looking for a quest.")
        unkarSays(neutral, "They're looking for a quest.")
        ladySays(confused, "A quest? Well we don't have any of those lying around.")
        unkarSays(neutral, "Well hang on. Maybe they could help us with this urgent matter.")
        ladySays(confused, "What urgent matter?")
        unkarSays(neutral, "The one we were just discussing. The one with the Doors of Dinh.")
        quest.start(access)
        ladySays(
            neutral,
            "Ah yes, the urgent matter with the Doors of Dinh. Very clever Councillor Unkar. " +
                "You put the human to work. I need a sherry.",
        )
        callForSherry()
        explainJob()
    }

    private suspend fun Dialogue.callForSherry() {
        ladySays(neutral, "Jorra! Bring me a sherry.")
        jorraSays("Yes Lady Lovakengj.")
    }

    private suspend fun Dialogue.explainJob() {
        unkarSays(neutral, "Human, we have a job for you.")
        chatPlayer(happy, "Great. What do you need?")
        unkarSays(
            neutral,
            "One of the finest smiths in Lovakengj, Undor, has been investigating issues with " +
                "the Doors of Dinh. We've just received word that he has found the problem. " +
                "However, he has requested we send assistance.",
        )
        quest.advance(player, STAGE_FIND_UNDOR)
        unkarSays(
            neutral,
            "Could you go to him and see what help he needs? You'll find him right outside the " +
                "Doors of Dinh, north of Arceuus.",
        )
        askCouncillor()
    }

    private suspend fun Dialogue.repeatJob() {
        unkarSays(neutral, "Human, we have given you a job to do. What else do you need?")
        chatPlayer(quiz, "What do you need me to do again?")
        unkarSays(
            neutral,
            "Go and speak to Undor and see what he has discovered. You'll find him outside the " +
                "Doors of Dinh, north of Arceuus.",
        )
        askCouncillor()
    }

    private suspend fun Dialogue.askCouncillor() {
        while (true) {
            when (menu(WHO to 1, DOORS to 2, LEAVE to 3)) {
                1 -> describeCouncillor()
                2 -> describeDoors()
                else -> {
                    chatPlayer(neutral, LEAVE)
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.describeCouncillor() {
        chatPlayer(quiz, WHO)
        unkarSays(
            neutral,
            "I'm Councillor Unkar, one of the members of the Kourend Council. We are responsible " +
                "for running the entire Kingdom of Great Kourend.",
        )
        chatPlayer(quiz, "What brings you to Lovakengj then?")
        unkarSays(
            neutral,
            "It's important for the Council to maintain a good relationship with the rulers of " +
                "the five cities. Although it is the Council that rules, we can only do so with " +
                "their support.",
        )
        unkarSays(
            neutral,
            "I'm here to help Lady Lovakengj out and to make sure she has everything she needs " +
                "to rule effectively.",
        )
    }

    private suspend fun Dialogue.describeDoors() {
        chatPlayer(quiz, DOORS)
        unkarSays(
            neutral,
            "They are a great set of doors built by a legendary smith, Dinh, in the early days " +
                "of Kourend. They were created to imprison a deadly beast known as the Wintertodt.",
        )
        if (quest.stage(player) == STAGE_COMPLETE) {
            unkarSays(
                neutral,
                "Unfortunately, the doors were recently damaged, putting Kourend at risk. The " +
                    "master smith Undor, managed to repair them though, something he couldn't " +
                    "have done without you.",
            )
        } else {
            unkarSays(
                neutral,
                "Unfortunately, although the Doors kept the beast contained for over a thousand " +
                    "years, they've recently started to fail. The master smith, Undor, was sent " +
                    "to investigate.",
            )
        }
    }

    private suspend fun Dialogue.reportBack() {
        ladySays(confused, LOST)
        chatPlayer(happy, "But I've done what you asked!")
        ladySays(confused, "Oh. What did I ask?")
        unkarSays(
            neutral,
            "We asked them to go and see what help Undor needed at the Doors of Dinh.",
        )
        ladySays(
            neutral,
            "That we did Councillor. Quite right. And what was it that Undor needed?",
        )
        chatPlayer(
            happy,
            "Undor had found some damage caused to the Doors of Dinh. He suspected someone had " +
                "sabotaged them. He asked me to fetch him Dinh's Hammer so that he could fix the " +
                "Doors.",
        )
        ladySays(quiz, "And?")
        chatPlayer(
            happy,
            "I found the hammer and gave it to Undor. He should be fixing the Doors as we speak.",
        )
        unkarSays(
            happy,
            "Well this is excellent news. With the Doors fixed, the Wintertodt poses a far " +
                "smaller threat to Kourend. Well done.",
        )
        ladySays(happy, "Yes, yes, wonderful stuff. I think I'll have a sherry to celebrate.")
        callForSherry()
        ladySays(short, "...")
        ladySays(quiz, "Councillor, why is the human still here?")
        unkarSays(neutral, "I think they want a reward, Lady Lovakengj.")
        ladySays(confused, "A reward?")
        unkarSays(neutral, "Yes, Lady Lovakengj.")
        ladySays(confused, "Oh.")
        ladySays(confused, "Well here you go, have this then.")
        val speaker = checkNotNull(npc)
        quest.complete(access) {
            startDialogue(speaker) {
                ladySays(confused, "Oh. The human is still here.")
                askLady()
            }
        }
    }

    private suspend fun Dialogue.greetHuman() {
        ladySays(happy, "Oh look, it's the human. Hello human.")
        if (quest.isOwedReward(player)) {
            ladySays(confused, "Apparently you need a reward or something? Here you go.")
            quest.claimReward(access)
        }
        askLady()
    }

    private suspend fun Dialogue.askLady() {
        while (true) {
            when (menu(YOURSELF to 1, LOVAKENGJ to 2, PLANS to 3, "Goodbye." to 4)) {
                1 -> describeHerself()
                2 -> describeLovakengj()
                3 -> describePlans()
                else -> {
                    chatPlayer(neutral, "Goodbye.")
                    ladySays(neutral, "Goodbye human.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.describeHerself() {
        chatPlayer(quiz, YOURSELF)
        ladySays(confused, "Myself? Oh.")
        ladySays(
            neutral,
            "Well I'm Vulcana Lovakengj, the head of Lovakengj House. I rule the city of " +
                "Lovakengj.",
        )
        chatPlayer(happy, "Cool.")
        chatPlayer(short, "...")
        chatPlayer(quiz, "Anything else?")
        ladySays(confused, "Oh... No I don't think so.")
        chatPlayer(neutral, "Huh, fair enough.")
    }

    private suspend fun Dialogue.describeLovakengj() {
        chatPlayer(quiz, LOVAKENGJ)
        ladySays(confused, "Lovakengj?")
        ladySays(happy, "Yes! I know a lot about Lovakengj!")
        ladySays(
            neutral,
            "Lovakengj is a city of dwarves. It's the only non-human city in Kourend.",
        )
        ladySays(
            neutral,
            "Lovakengj is very important you know. The resources mined here are used throughout " +
                "the kingdom. Weapons, armour, tools, buildings...",
        )
        ladySays(neutral, "All sorts of things come out of Lovakengj.")
    }

    private suspend fun Dialogue.describePlans() {
        chatPlayer(quiz, PLANS)
        ladySays(confused, "My plans? Hmm let me see now...")
        ladySays(happy, "Ah, I know. I'll have a sherry.")
        callForSherry()
    }

    private suspend fun Dialogue.ladySays(expression: MesAnimType, text: String) =
        chatNpcSpecific("Lady Vulcana Lovakengj", LADY, expression, text)

    private suspend fun Dialogue.unkarSays(expression: MesAnimType, text: String) =
        chatNpcSpecific("Councillor Unkar", COUNCILLOR, expression, text)

    private suspend fun Dialogue.jorraSays(text: String) =
        chatNpcSpecific("Jorra", JORRA, neutral, text)

    private companion object {
        const val LADY = "npc.vulcana_lovakengj_vis"
        const val COUNCILLOR = "npc.councillor_unkar_vis"
        const val JORRA = "npc.lovakengj_assistant_vis"

        const val LOST = "The human seems a bit lost Councillor. Could you help them please."
        const val WHO = "Who are you?"
        const val DOORS = "What are the Doors of Dinh?"
        const val LEAVE = "I'll get going."
        const val YOURSELF = "Tell me about yourself."
        const val LOVAKENGJ = "Tell me about Lovakengj."
        const val PLANS = "Tell me about your plans."
    }
}

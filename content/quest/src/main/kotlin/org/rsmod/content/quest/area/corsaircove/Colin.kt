package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Colin @Inject constructor(private val scene: ColinScene) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.corscurs_cabinboy_sick") { startDialogue(it.npc) { colin() } }
        onOpNpc1("npc.corscurs_cabinboy") { startDialogue(it.npc) { colin() } }
    }

    private suspend fun Dialogue.colin() {
        if (player.curseStage < CurseStage.AT_THE_COVE) {
            tooSickToChat()
            return
        }
        when {
            player.curseStage >= CurseStage.ITHOI_SLAIN -> colinIthoiKilled()
            player.curseStage >= CurseStage.ITHOI_EXPOSED -> colinIthoiExposed()
            player.curseStage >= CurseStage.ITHOI_CONFESSED -> colinIthoiConfessed()
            player.curseStage >= CurseStage.BOTH_CREWMATES_REPORTED -> colinFiringQuestion()
            player.curseStage >= CurseStage.HEARD_OF_DINNER -> colinDinnerQuestion()
            player.curseColin >= CurseColin.REASSURED -> colinAfterwards()
            player.curseColin == CurseColin.TELESCOPE_USED -> colinReassured()
            player.curseColin == CurseColin.INTERVIEWED -> colinWaiting()
            player.curseIthoi == 0 -> colinPreIthoi()
            else -> colinInterview()
        }
    }

    private suspend fun Dialogue.colinPreIthoi() {
        chatNpc(
            worried,
            "I'm sorry! Tell her I'm sorry!<br>Then maybe she'll make the pain stop...",
        )
        val ask =
            choice2(CURSED_OPENER, true, "Perhaps you can tell me about it another time.", false)
        if (!ask) {
            chatPlayer(neutral, "Perhaps you can tell me about it another time.")
            chatNpc(neutral, "I'll be here. I'm not going anywhere while I feel so sick.")
            return
        }
        chatPlayer(happy, CURSED_OPENER)
        chatNpc(
            sad,
            "Yes, that's what it must be. Ithoi, the navigator, always told us to beware of " +
                "curses. You should talk to him - he really knows about these things.",
        )
        chatNpc(
            neutral,
            "Ithoi lives in the hut to the south-west, nearest to the sea.",
        )
    }

    private suspend fun Dialogue.colinInterview() {
        chatNpc(
            worried,
            "I'm sorry! Tell her I'm sorry!<br>Then maybe she'll make the pain stop...",
        )

        val ask =
            choice2(CURSED_OPENER, true, "Perhaps you can tell me about it another time.", false)
        if (!ask) {
            chatPlayer(neutral, "Perhaps you can tell me about it another time.")
            chatNpc(neutral, "I'll be here. I'm not going anywhere while I feel so sick.")
            return
        }

        chatPlayer(happy, CURSED_OPENER)
        chatNpc(
            sad,
            "Yes, that's what it must be. Ithoi, the navigator, always told us to beware " +
                "of curses.",
        )
        chatPlayer(neutral, MET_ITHOI)
        chatNpc(
            worried,
            "This is all my fault. But I didn't mean to upset her. I just thought we could be " +
                "friends. Now I must have upset her, and she's cursed us all!",
        )
        chatNpc(
            sad,
            "Ithoi always told us that bad things happen to sailors who get involved with " +
                "mermaids, but I didn't believe him. I should have listened! But I'll tell you " +
                "what happened...",
        )

        scene.play(this)
    }

    private suspend fun Dialogue.colinWaiting() {
        chatNpc(worried, COLIN_GREETING)
        when (
            choice2(
                "Where did you find this mermaid?",
                1,
                "Nope, I've not seen any mermaids round here.",
                2,
            )
        ) {
            1 -> {
                chatPlayer(quiz, "Where did you find this mermaid?")
                chatNpc(
                    neutral,
                    "I was using Ithoi's telescope to look out at the sea, imagining the strange " +
                        "lands and fantastic creatures Ithoi's always telling us he's seen, and " +
                        "I saw her.",
                )
            }
            else -> {
                chatPlayer(neutral, "Nope, I've not seen any mermaids round here.")
                chatNpc(worried, "Oh dear, oh dear. Maybe we'll be cursed forever!")
            }
        }
    }

    private suspend fun Dialogue.colinDinnerQuestion() {
        chatNpc(worried, "Have you found out how we all got cursed?")
        val ask = choice2("I hear it happened straight after dinner.", true, STILL_LOOKING, false)
        if (!ask) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }
        chatPlayer(quiz, "I hear it happened straight after dinner.")
        chatNpc(
            neutral,
            "That's right. Gnocci had cooked us some swordfish. It didn't taste as good as his " +
                "usual cooking, but I didn't complain. The Captain doesn't like complainers.",
        )
        chatNpc(
            worried,
            "Then we all started feeling sick and clammy. That was when the Captain and Ithoi " +
                "came back from their parlay, and Ithoi looked sick too.",
        )
        chatPlayer(neutral, "Okay, thanks.")
    }

    private suspend fun Dialogue.colinFiringQuestion() {
        chatNpc(worried, "Have you found out how we all got cursed?")
        val ask =
            choice2("I hear the Captain's thinking of firing Ithoi.", true, STILL_LOOKING, false)
        if (!ask) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }
        chatPlayer(quiz, "I hear the Captain's thinking of firing Ithoi.")
        chatNpc(
            neutral,
            "Well, I suppose we don't need a navigator these days, and he's not very good at " +
                "anything else. But I don't see why that's got anything to do with the curse.",
        )
        chatPlayer(neutral, "Okay, thanks.")
    }

    private suspend fun Dialogue.colinIthoiConfessed() {
        chatNpc(worried, "Have you solved the curse yet?")
        val ask =
            choice2(
                "Ithoi admits poisoning you all and faking the curse.",
                true,
                STILL_LOOKING,
                false,
            )
        if (!ask) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }
        chatPlayer(quiz, "Ithoi admits poisoning you all and faking the curse.")
        chatNpc(
            confused,
            "That can't be right - he looks as sick as the rest of us. Maybe he's delerious and " +
                "doesn't know what he's saying.",
        )
    }

    private suspend fun Dialogue.colinIthoiExposed() {
        chatNpc(worried, "So what's going on now?")
        val ask =
            choice2(
                "Ithoi's faked the curse. I've seen him running around, healthy.",
                true,
                STILL_LOOKING,
                false,
            )
        if (!ask) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }
        chatPlayer(quiz, "Ithoi's faked the curse. I've seen him running around, healthy.")
        chatNpc(
            happy,
            "It sounds like there isn't a curse after all! Maybe I'll recover soon from whatever " +
                "he did to me.",
        )
    }

    private suspend fun Dialogue.colinIthoiKilled() {
        chatNpc(worried, "So what's going on now?")
        when (
            choice2(
                "Ithoi faked the curse, and I've killed him.",
                true,
                "Not much.",
                false,
            )
        ) {
            true -> {
                chatPlayer(quiz, "Ithoi faked the curse, and I've killed him.")
                chatNpc(
                    happy,
                    "Who'd have thought Ithoi would do such a thing? I guess if there isn't " +
                        "really a curse, I'll get better soon. In fact I feel better already.",
                )
            }
            false -> chatPlayer(neutral, "Not much.")
        }
    }

    private suspend fun Dialogue.colinReassured() {
        chatNpc(worried, COLIN_GREETING)
        chatPlayer(
            laugh,
            "I've looked through that telescope myself.<br>That wasn't a mermaid.<br>That was a " +
                "wet ogre.",
        )
        chatNpc(shocked, "What?")
        if (access.metBugs()) {
            chatPlayer(
                quiz,
                "I've met that ogre before. He lives with his dad in the Feldip Hills. He's " +
                    "definitely not a mermaid.",
            )
        } else {
            chatPlayer(happy, "He's definitely not a mermaid.")
        }

        player.curseColin = CurseColin.REASSURED
        player.ruleOutTheories()

        chatNpc(
            confused,
            "Oh. Oh, I see. Okay... I guess that means I didn't upset a mermaid after all. So " +
                "the curse isn't my fault! Thank you!",
        )

        colinAfterwards()
    }

    private suspend fun Dialogue.colinAfterwards() {
        chatPlayer(quiz, "How are you feeling?")
        chatNpc(
            sad,
            "I still feel awful. But I'm glad you've proven it wasn't my fault that we got " +
                "cursed. I hope you can work out what brought it on us.",
        )
        chatPlayer(neutral, "I'll be on the case.")
    }

    private companion object {
        const val COLIN_GREETING = "Have you found the mermaid yet?<br>Will she forgive me?"
    }
}

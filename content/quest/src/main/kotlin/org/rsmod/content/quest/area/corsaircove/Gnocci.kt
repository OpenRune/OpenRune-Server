package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Gnocci @Inject constructor(private val scene: GnocciScene) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.corscurs_cook_sick") { startDialogue(it.npc) { gnocci() } }
        onOpNpc1("npc.corscurs_cook") { startDialogue(it.npc) { gnocci() } }
        onOpNpc1("npc.corscurs_cook_postquest") { startDialogue(it.npc) { gnocci() } }
    }

    private suspend fun Dialogue.gnocci() {
        if (player.curseStage < CurseStage.AT_THE_COVE) {
            tooSickToChat()
            return
        }
        if (player.curseStage >= CurseStage.COMPLETE) {
            chatNpc(
                happy,
                "I'm really grateful to you for clearing up what Ithoi did to us. The rest of " +
                    "the Corsairs will appreciate my cooking even more now!",
            )
            chatPlayer(happy, "That's good for you!")
            return
        }
        when {
            player.curseStage >= CurseStage.ITHOI_SLAIN -> gnocciIthoiKilled()
            player.curseStage >= CurseStage.ITHOI_EXPOSED -> gnocciIthoiExposed()
            player.curseStage >= CurseStage.ITHOI_CONFESSED -> gnocciIthoiConfessed()
            player.curseStage >= CurseStage.BOTH_CREWMATES_REPORTED -> gnocciNamingQuestion()
            player.curseStage >= CurseStage.HEARD_OF_DINNER -> gnocciDinnerQuestion()
            player.curseGnocci >= CurseGnocci.REASSURED -> gnocciAfterwards()
            player.curseGnocci == CurseGnocci.DOLL_DUG -> gnocciReassured()
            player.curseGnocci == CurseGnocci.INTERVIEWED -> gnocciWaiting()
            player.curseIthoi == 0 -> gnocciPreIthoi()
            else -> gnocciInterview()
        }
    }

    private suspend fun Dialogue.gnocciPreIthoi() {
        chatNpc(sad, "My stomach!")
        val ask = choice2(CURSED_OPENER, true, "My lower intestine!", false)
        if (!ask) {
            chatPlayer(neutral, "My lower intestine!")
            chatNpc(
                sad,
                "... look, I'm in a lot of pain here. We're not playing Name Your Favourite " +
                    "Body Part.",
            )
            chatPlayer(neutral, "Yes, I hear you've been cursed.")
        } else {
            chatPlayer(happy, CURSED_OPENER)
        }
        chatNpc(
            worried,
            "Yes, I think She did this to us.<br>I should have left Her alone.<br>Ithoi told us " +
                "to beware of this kind of thing.",
        )
        chatNpc(
            neutral,
            "Ithoi's been cursed too. You can probably find him in his hut, south-west from here.",
        )
    }

    private suspend fun Dialogue.gnocciInterview() {
        chatNpc(sad, "My stomach!")

        val ask = choice2(CURSED_OPENER, true, "My lower intestine!", false)
        if (!ask) {
            chatPlayer(neutral, "My lower intestine!")
            chatNpc(
                sad,
                "... look, I'm in a lot of pain here. We're not playing Name Your Favourite " +
                    "Body Part.",
            )
            chatPlayer(neutral, "Yes, I hear you've been cursed.")
        } else {
            chatPlayer(happy, CURSED_OPENER)
        }

        chatNpc(
            worried,
            "Yes, I think She did this to us.<br>I should have left Her alone.<br>Ithoi told us " +
                "to beware of this kind of thing.",
        )
        chatPlayer(neutral, MET_ITHOI)
        chatNpc(
            worried,
            "It's all my fault, I know it is.<br>I've awoken Her, and now She's done this to us!",
        )
        chatPlayer(quiz, "Who are you talking about?")
        chatNpc(
            worried,
            "I'll explain... See, I'm the cook, and I have to find the food as well " +
                "as cooking it...",
        )

        scene.play(this)
    }

    private suspend fun Dialogue.gnocciWaiting() {
        chatNpc(sad, GNOCCI_GREETING)
        when (
            choice2(
                "Where did you say this happened?",
                1,
                "No, I've not.",
                2,
            )
        ) {
            1 -> {
                chatPlayer(quiz, "Where did you say this happened?")
                chatNpc(
                    worried,
                    "On the beach, to the west of the cove. Near a big tree. I buried Her in the " +
                        "sand, but I can still feel her eyes staring into my soul. Please find " +
                        "Her, and kill the demon inside!",
                )
            }
            else -> {
                chatPlayer(neutral, "No, I've not.")
                chatNpc(sad, "Oh dear, I feel terrible. Please help us soon.")
            }
        }
    }

    private suspend fun Dialogue.gnocciDinnerQuestion() {
        chatNpc(sad, "Have you solved the curse yet?")
        val options =
            if (player.arsenReported) {
                choice3(
                    "I hear it happened straight after dinner.",
                    1,
                    "I hear the Captain's thinking of firing Ithoi.",
                    2,
                    STILL_LOOKING,
                    3,
                )
            } else {
                choice2("I hear it happened straight after dinner.", 1, STILL_LOOKING, 3)
            }
        when (options) {
            1 -> {
                chatPlayer(quiz, "I hear it happened straight after dinner.")
                chatNpc(
                    angry,
                    "Hey, don't go blaming the cook just because the curse began after dinner. I " +
                        "didn't even cook that meal. I'd been too scared of the possessed doll...",
                )
                chatPlayer(laugh, "You mean the clockwork doll?")
                chatNpc(angry, "It's an easy mistake to make!")

                player.reportIthoi(CurseFirstReport.GNOCCI)
                chatNpc(
                    sad,
                    "Anyway I didn't dare try to fish after that, and Ithoi volunteered to do " +
                        "all the fishing and cooking instead, before he went off for his parlay " +
                        "with Captain Tock.",
                )
                chatNpc(
                    confused,
                    "Anyway, Ithoi got sick without even eating it, so it can't be the food.",
                )
            }
            2 -> {
                chatPlayer(quiz, "I hear the Captain's thinking of firing Ithoi.")
                chatNpc(
                    neutral,
                    "I don't see why that's got anything to do with the curse.",
                )
                chatPlayer(neutral, "Perhaps not.")
            }
            else -> chatPlayer(neutral, STILL_LOOKING)
        }
    }

    private suspend fun Dialogue.gnocciNamingQuestion() {
        chatNpc(sad, "Have you solved the curse yet?")
        val ask =
            choice2("So you say Ithoi prepared that meal?", true, STILL_LOOKING, false)
        if (!ask) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }
        chatPlayer(quiz, "So you say Ithoi prepared that meal?")
        chatNpc(
            neutral,
            "Yes, he volunteered to do all the fishing and cooking for me, even though he knew " +
                "he'd miss dinner for his parlay with Captain Tock. Ithoi's a good soul.",
        )
        chatPlayer(neutral, "Okay, thanks.")
    }

    private suspend fun Dialogue.gnocciIthoiConfessed() {
        chatNpc(sad, "Have you solved the curse yet?")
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
            "If Ithoi's been afflicted by the curse as badly as I have, he might be half out of " +
                "his mind with pain. I'm sure he doesn't know what he's saying.",
        )
    }

    private suspend fun Dialogue.gnocciIthoiExposed() {
        chatNpc(sad, "Can you tell me what's going on now?")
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
        chatNpc(angry, "Make sure he gets what's coming to him. No-one poisons my crew!")
    }

    private suspend fun Dialogue.gnocciIthoiKilled() {
        chatNpc(sad, "Can you tell me what's going on now?")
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
                    sad,
                    "You think you know a guy, and then he does a thing like this! Oh well, I " +
                        "hope I recover soon from whatever he did to me.",
                )
            }
            false -> chatPlayer(neutral, "Not much.")
        }
    }

    private suspend fun Dialogue.gnocciReassured() {
        chatNpc(sad, GNOCCI_GREETING)
        chatPlayer(
            laugh,
            "Well, sort of. That doll wasn't possessed at all.<br>It was a clockwork toy. " +
                "They're supposed to move.",
        )

        player.curseGnocci = CurseGnocci.REASSURED
        player.ruleOutTheories()

        chatNpc(
            confused,
            "Clockwork? Oh, that would explain how it moved.<br>Ahem.<br>Well, I suppose the " +
                "curse didn't come from Her.",
        )

        gnocciAfterwards()
    }

    private suspend fun Dialogue.gnocciAfterwards() {
        chatNpc(sad, "I hope you can find the real cause soon.")
        chatPlayer(sad, "Still trying.")
    }

    private companion object {
        const val GNOCCI_GREETING =
            "Have you tried to destroy Her yet?<br>Her eyes, those terrible eyes!"
    }
}

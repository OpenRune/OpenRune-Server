package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Arsen : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.corscurs_thief_sick") { startDialogue(it.npc) { arsen() } }
        onOpNpc1("npc.corscurs_thief") { startDialogue(it.npc) { arsen() } }
        onOpNpc1("npc.corscurs_thief_postquest") { startDialogue(it.npc) { arsen() } }
    }

    private suspend fun Dialogue.arsen() {
        if (player.curseStage < CurseStage.AT_THE_COVE) {
            tooSickToChat()
            return
        }
        when {
            player.curseStage >= CurseStage.COMPLETE -> arsenRecovered()
            player.curseStage >= CurseStage.ITHOI_SLAIN -> arsenIthoiKilled()
            player.curseStage >= CurseStage.ITHOI_EXPOSED -> arsenIthoiExposed()
            player.curseStage >= CurseStage.ITHOI_CONFESSED -> arsenIthoiConfessed()
            player.curseStage >= CurseStage.HEARD_OF_DINNER -> arsenMotive()
            player.curseArsen >= CurseArsen.REASSURED -> arsenAfterwards()
            player.curseArsen == CurseArsen.TOLD_OF_TESS -> arsenReassured()
            player.curseArsen == CurseArsen.RELIC_RETURNED -> arsenReassured()
            player.curseArsen == CurseArsen.RELIC_TAKEN -> arsenWaitingForTess()
            player.curseArsen == CurseArsen.INTERVIEWED -> arsenWaitingForTock()
            player.curseIthoi == 0 -> arsenPreIthoi()
            else -> arsenInterview()
        }
    }

    private suspend fun Dialogue.arsenPreIthoi() {
        chatNpc(sad, "Urgh!")
        val ask = choice2(CURSED_OPENER, true, "Urgh to you too, with candy sprinkles on.", false)
        if (!ask) {
            chatPlayer(neutral, "Urgh to you too, with candy sprinkles on.")
            chatNpc(neutral, "A sympathetic soul you are. I'm in real pain here.")
            chatPlayer(neutral, "Yes, I hear you've been cursed.")
        } else {
            chatPlayer(happy, CURSED_OPENER)
        }
        chatNpc(
            sad,
            "I think so. That navigator, Ithoi, always warned us that this kind of thing could " +
                "happen, but I didn't think it could possibly be real. But now this has " +
                "happened, and I think it's my fault.",
        )
        chatNpc(
            neutral,
            "You should maybe see what Ithoi thinks. He's been cursed too, so I guess he'll be " +
                "in his hut, off to the south-west, near the shore.",
        )
    }

    private suspend fun Dialogue.arsenInterview() {
        chatNpc(sad, "Urgh!")

        val ask = choice2(CURSED_OPENER, true, "Urgh to you too, with candy sprinkles on.", false)
        if (!ask) {
            chatPlayer(neutral, "Urgh to you too, with candy sprinkles on.")
            chatNpc(neutral, "A sympathetic soul you are. I'm in real pain here.")
            chatPlayer(neutral, "Yes, I hear you've been cursed.")
        } else {
            chatPlayer(happy, CURSED_OPENER)
        }

        chatNpc(
            sad,
            "I think so. That navigator, Ithoi, always warned us that this kind of thing " +
                "could happen.",
        )
        chatPlayer(neutral, MET_ITHOI)
        chatNpc(sad, "I'm afraid it may be all my fault.")
        chatPlayer(quiz, "Oh?")
        chatNpc(
            sad,
            "Captain Tock had me exploring some caves, west of the cove. I'm a thief, see, like " +
                "my brother Francois, and the Captain thought I could sneak past the monsters " +
                "without being noticed.",
        )
        chatNpc(
            worried,
            "Well, I climbed down the vines, and found a big cave filled with terrifying ogres!",
        )

        player.curseArsen = CurseArsen.TELLING_STORY

        chatNpc(
            sad,
            "I'd hoped I could use my amazing Thieving skills to avoid them seeing me, but I was " +
                "out of luck. By the time I'd finished clambering down the ladder, they'd " +
                "spotted me.",
        )
        chatPlayer(bored, "So you were trying to explore that ogre cave, and the ogres saw you?")
        chatNpc(
            worried,
            "Yes. I quickly grabbed some loot, so I wouldn't have to face the Captain " +
                "empty-handed, and fled up the ladder before the ogres could kill me!",
        )
        chatNpc(
            sad,
            "But a couple of days later we all fell ill. I think what I stole must have been " +
                "some kind of sacred relic, and the shamans in the cave have cursed us for " +
                "stealing it.",
        )

        player.curseArsen = CurseArsen.INTERVIEWED

        chatNpc(
            quiz,
            "Maybe you could get the relic back from the Captain, and return it to the ogres? " +
                "And tell them I'm very sorry. Then perhaps they'll lift the curse.",
        )
        chatPlayer(neutral, "I see.")
    }

    private suspend fun Dialogue.arsenWaitingForTock() {
        chatNpc(
            quiz,
            "Have you got that relic back from Captain Tock? Maybe if you return it to the " +
                "ogres, they'll lift the curse.",
        )
        chatPlayer(neutral, "Nope, I've not done that.")
        chatNpc(sad, "Oh dear.")
    }

    private suspend fun Dialogue.arsenWaitingForTess() {
        chatNpc(
            quiz,
            "Have you got that relic back from Captain Tock? Maybe if you return it to the " +
                "ogres, they'll lift the curse.",
        )
        chatNpc(sad, "Please take it back to the ogres for me, and tell them I'm sorry.")
    }

    private suspend fun Dialogue.arsenReassured() {
        chatNpc(quiz, ARSEN_GREETING)

        player.curseArsen = CurseArsen.TOLD_OF_TESS

        chatPlayer(
            laugh,
            "Their chief, Tess, says that wasn't a sacred relic at all. It was her tooth-pick.",
        )
        chatNpc(
            confused,
            "Are you telling me the ogres cursed us all because I stole their chief's tooth-pick?",
        )

        player.curseArsen = CurseArsen.REASSURED

        chatPlayer(
            laugh,
            "She didn't care - she's got lots of tooth-picks, and she just thought you were some " +
                "kind of weirdo when you stole one. They never cursed you at all.",
        )
        player.ruleOutTheories()

        chatNpc(
            confused,
            "Oh. That's a relief, I guess.<br>Um... thank you for your help.<br>But I do wonder " +
                "where the curse really came from.",
        )

        chatPlayer(sad, NOT_DONE_INVESTIGATING)
    }

    private suspend fun Dialogue.arsenAfterwards() {
        chatNpc(quiz, ARSEN_GREETING)
        chatPlayer(sad, NOT_DONE_INVESTIGATING)
    }

    private suspend fun Dialogue.arsenMotive() {
        chatNpc(sad, "Do you know how we all got cursed?")

        val ask =
            choice2("I hear Ithoi cooked the meal you ate that night.", true, STILL_LOOKING, false)
        if (!ask) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }

        chatPlayer(shifty, "I hear Ithoi cooked the meal you ate that night.")
        chatNpc(
            confused,
            "I suppose Ithoi's trying to be extra helpful at the moment. Don't tell anyone, but " +
                "Ithoi might not be in our crew much longer.",
        )

        player.reportIthoi(CurseFirstReport.ARSEN)
        chatNpc(
            shifty,
            "My brother, Francois, says the Captain will make him second-in-command if he " +
                "completes his mission. That's Ithoi's rank, but we don't need a navigator now " +
                "we've settled here, and he can't do much else.",
        )

        val askMission =
            choice2("What is the mission Francois is doing?", true, "Okay, thanks.", false)
        if (askMission) {
            chatPlayer(quiz, "What is the mission Francois is doing?")
            chatNpc(shifty, "That's a secret.")
        }
        chatPlayer(neutral, "Okay, thanks.")
    }

    private suspend fun Dialogue.arsenIthoiConfessed() {
        chatNpc(sad, "Do you know how we all got cursed?")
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
            "He's had a lot to worry about, with losing his place on the crew, and now he's sick " +
                "from the curse too. He must have gone mad and started babbling.",
        )
    }

    private suspend fun Dialogue.arsenIthoiExposed() {
        chatNpc(sad, "What's happening now?")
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
        chatNpc(angry, "Give him what he deserves!")
    }

    private suspend fun Dialogue.arsenIthoiKilled() {
        chatNpc(sad, "What's happening now?")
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
                    neutral,
                    "I really didn't think he was like that. Still, if there isn't really a " +
                        "curse, I suppose we'll just get better from whatever he did to us. I " +
                        "don't feel so bad now.",
                )
            }
            false -> chatPlayer(neutral, "Not much.")
        }
    }

    private suspend fun Dialogue.arsenRecovered() {
        chatNpc(
            happy,
            "Thanks again for clearing up that 'curse'. Ever since you proved it wasn't " +
                "supernatural, I've been feeling a lot better.",
        )
        chatPlayer(happy, "You're welcome.")
    }

    private companion object {
        const val NOT_DONE_INVESTIGATING = "I'm not done investigating yet."

        const val ARSEN_GREETING =
            "Have you returned the sacred relic to the ogres? Will they forgive me and lift the " +
                "curse?"
    }
}

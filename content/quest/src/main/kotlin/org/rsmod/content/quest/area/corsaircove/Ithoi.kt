package org.rsmod.content.quest.area.corsaircove

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Ithoi : PluginScript() {
    override fun ScriptContext.startup() {
        val teased =
            listOf("obj.abyssal_whip", "obj.feather").mapNotNull(ServerCacheManager::getItem)
        for (symbol in listOf("npc.corscurs_navigator_sick", "npc.corscurs_navigator")) {
            val ithoi = checkNotNull(ServerCacheManager.getNpc(symbol)) { symbol }
            onOpNpc1(symbol) { startDialogue(it.npc) { ithoi() } }
            for (item in teased) {
                onOpNpcU(ithoi, item) { startDialogue(it.npc) { wrongSortOfFantasy() } }
            }
        }
    }

    private suspend fun Dialogue.wrongSortOfFantasy() {
        chatNpc(
            angry,
            "Arrr, Old School RuneScape isn't that sort of fantasy game, in case ye hadn't been " +
                "told that a-fore today.",
        )
    }

    private suspend fun Dialogue.ithoi() {
        if (player.curseStage < CurseStage.AT_THE_COVE) {
            tooSickToChat()
            return
        }
        when {
            player.curseStage >= CurseStage.ITHOI_EXPOSED -> ithoiAfterExposed()
            player.curseStage >= CurseStage.ITHOI_CONFESSED -> ithoiRefusesToGetUp()
            player.curseStage >= CurseStage.BOTH_CREWMATES_REPORTED -> ithoiAccused()
            player.curseStage >= CurseStage.HEARD_OF_DINNER -> ithoiDinnerQuestion()
            player.curseIthoi > 0 -> ithoiInvestigation()
            else -> ithoiInterview()
        }
    }

    private suspend fun Dialogue.ithoiInterview() {
        chatNpc(sad, "Arrr, we be cursed, we be CURSED!<br>It be a curse upon us!")

        val ask = choice2(CURSED_OPENER, true, "I think I'll leave you to get on with it.", false)
        if (!ask) {
            chatPlayer(neutral, "I think I'll leave you to get on with it.")
            chatNpc(sad, "... arrr.")
            return
        }

        chatPlayer(happy, CURSED_OPENER)
        chatNpc(angry, "Aye? D'ye think so? Really?<br>Am I not a picture of health an' beauty?")
        chatNpc(angry, "YES - WE'VE BEEN CURSED!")
        chatNpc(
            sad,
            "I've sailed the seas all my life. I sailed the seas as a man, like I " +
                "sailed 'em as a boy.",
        )
        chatNpc(
            shifty,
            "I even sailed the seas during that tricky phase in between, when ye'r not quite a " +
                "man yet, but ye'r not really a boy anymore. But I don't want to talk about that " +
                "bit.",
        )
        chatPlayer(confused, "Um...")
        chatNpc(
            angry,
            "The point I'm makin' is that I know the seas like I know the palm of my hand. I've " +
                "been to strange lands an' seen things that'll make yer juices turn in yer veins.",
        )
        chatNpc(
            shifty,
            "I've seen dancing fish-women, monkey-kings, huge men in turbans from the far West " +
                "selling treasure maps - you name it, an' I've seen it.",
        )
        chatNpc(
            laugh,
            "There be more things in the world than ye dreams of in yer fancy book-learnin'! An' " +
                "most of 'em be hostile. Could be any number of things brought this curse upon " +
                "us. Demons, evil spirits, anything!",
        )

        player.curseIthoi = 1

        chatPlayer(neutral, "Okay, it doesn't sound like you know what's behind the curse. Thanks.")
        chatNpc(shifty, "Arrr!")

        player.ruleOutTheories()
    }

    private suspend fun Dialogue.ithoiInvestigation() {
        chatNpc(
            quiz,
            "Ye be back? Tell me, do those scurvy Corsairs take the curse seriously?",
        )
        chatPlayer(quiz, "I've been hearing about what might have caused it...")
        chatPlayer(
            neutral,
            "Colin thought he upset a mermaid, and she might have cursed you all in revenge.",
        )
        chatNpc(
            sad,
            "Arrr! That'll teach him to meddle with such folk. Colin should stick to what he's " +
                "good at.",
        )
        chatPlayer(
            neutral,
            "Gnocci fished a doll out of the water, and he thought it might have been possessed " +
                "by an evil spirit.",
        )
        chatNpc(
            laugh,
            "Arrr chuckie chuckie chuckie! That'll teach him to play with dolls at his age. " +
                "Dolls can be frightening.",
        )
        chatPlayer(
            neutral,
            "Arsen stole what he thought was a sacred relic from the ogre cave, and he said " +
                "their shamans might have cursed you in revenge.",
        )
        chatNpc(
            shifty,
            "Arrr! Ogre women be powerful, an' Arsen be a fool.",
        )
        chatPlayer(neutral, "I'll carry on trying to solve the curse.")
        chatNpc(neutral, "Arrr! Off ye goes...")
    }

    private suspend fun Dialogue.ithoiDinnerQuestion() {
        chatNpc(quiz, "Ye be back? Have ye been investigatin' the curse?")
        val ask = choice2("I hear it happened straight after dinner.", true, STILL_LOOKING, false)
        if (!ask) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }
        chatPlayer(quiz, "I hear it happened straight after dinner.")
        chatNpc(
            angry,
            "Arrr! That be wrong! I were away for a parlay with Captain Tock, an' I didn't eat " +
                "that dinner at all. The Captain can tell ye so himself.",
        )
        chatNpc(angry, "So it must be a curse. A CURSE!")
        chatPlayer(neutral, "Okay, thanks.")
    }

    private suspend fun Dialogue.ithoiAccused() {
        chatNpc(quiz, "Ye be back? Have ye been investigatin' the curse?")

        val accuse =
            choice2(
                "I hear you cooked the meal they ate before getting sick.",
                true,
                STILL_LOOKING,
                false,
            )
        if (!accuse) {
            chatPlayer(neutral, STILL_LOOKING)
            return
        }

        chatPlayer(angry, "I hear you cooked the meal they ate before getting sick.")
        chatNpc(
            angry,
            "Arrr? And what if I did? Can't an old sailor help his crew without interfering " +
                "young land-lubbers making accusations?",
        )
        chatNpc(
            shifty,
            "Besides, if ye be sayin' I poisoned my crew, why would I do such a thing? Why would " +
                "I poison 'em an' then pretend to be sick too?",
        )

        val motive =
            choice3(
                "Maybe because the Captain's thinking of firing you.",
                1,
                "Maybe you're just a nasty person.",
                2,
                "I don't know your reason.",
                3,
            )

        if (motive != 1) {
            if (motive == 2) {
                chatPlayer(quiz, "Maybe you're just a nasty person.")
            } else {
                chatPlayer(sad, "I don't know your reason.")
            }
            chatNpc(
                angry,
                "Bah! Ye can't even think of a reason why I'd want to poison the crew, so don't " +
                    "bother me with yer accusations.",
            )
            chatPlayer(angry, "Well, maybe I'll find a reason soon...")
            return
        }

        chatPlayer(
            quiz,
            "Maybe because the Captain's thinking of firing you - Arsen heard it from his " +
                "brother. The Corsairs don't need a navigator anymore.",
        )

        player.curseStage = CurseStage.ITHOI_CONFESSED

        chatNpc(
            shocked,
            "Arrr! Too clever ye be... I heard the Captain might kick me off the crew, so I " +
                "poisoned the dinner, an' acted sick too. Now they think they're cursed, so " +
                "they'll want me around, wi' my knowledge o' such things!",
        )
        chatNpc(
            laugh,
            "But they all think I'm sick, so they'll never believe I'm behind it. Hahaha!",
        )
        chatPlayer(angry, "We'll see what they have to say about that!")
    }

    private suspend fun Dialogue.ithoiRefusesToGetUp() {
        chatNpc(angry, "What d'ye want now?")

        val accuse =
            choice2("I know you've faked the curse.", true, "Um... nothing, really.", false)
        if (!accuse) {
            chatPlayer(neutral, "Um... nothing, really.")
            return
        }

        chatPlayer(angry, "I know you've faked the curse.")

        if (player.curseStage < CurseStage.ITHOI_CHALLENGED) {
            player.curseStage = CurseStage.ITHOI_CHALLENGED
        }

        chatNpc(
            laugh,
            "The Corsairs all think I'm sick too, even though I never ate the food. An' ye'll " +
                "never make me prove that I'm healthy - I ain't gettin' up! So they'll keep " +
                "believing in the curse.",
        )

        val bet =
            choice2("I bet I can prove you're well enough to get up.", true, "I'll be back.", false)
        if (!bet) {
            chatPlayer(angry, "I'll be back.")
            return
        }

        chatPlayer(angry, "I bet I can prove you're well enough to get up.")
        chatNpc(
            angry,
            "Ye'll never make me get up! I ain't afraid of cold, nor of wet, nor of anythin' ye " +
                "can do in here.",
        )
    }

    private suspend fun Dialogue.ithoiAfterExposed() {
        chatNpc(angry, "What d'ye want now?")
        when (
            choice2(
                "I saw you running around! You're not sick!",
                true,
                "Um... nothing, really.",
                false,
            )
        ) {
            true -> {
                chatPlayer(angry, "I saw you running around! You're not sick!")
                chatNpc(
                    shifty,
                    "So long as that old fool, Tock, believes it's a curse, I've nothing to fear " +
                        "from ye flapping yer mouth.",
                )
                chatPlayer(angry, "We'll see what the Captain has to say about that.")
            }
            false -> chatPlayer(neutral, "Um... nothing, really.")
        }
    }
}

package org.rsmod.content.areas.city.rellekka.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.AncientRingRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.util.fremennikName
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PeerTheSeer : PluginScript() {
    private var Player.learnedFusing by boolVarBit("varbit.dt2_player_learned_icon_fusing")

    private enum class Choice {
        Future,
        Combine,
        Bank,
        Nothing,
    }

    private class Prediction(val start: String, val picks: List<String>, val end: String)

    // TODO(content): wallasalki bone armour and the Deposit-items option
    override fun ScriptContext.startup() {
        onOpNpc1("npc.viking_peer") { startDialogue(it.npc) { talk() } }
    }

    private suspend fun Dialogue.talk() {
        if (!QuestRequirements.hasCompleted(player, "quest_fremenniktrials")) {
            // UNVERIFIED: expression (wiki transcript)
            chatNpc(neutral, "I have no interest in talking to you just now outerlander.")
            return
        }
        val kin = if (access.isBodyTypeB()) "sister" else "brother"
        chatPlayer(happy, "Hello Peer.")
        chatNpc(
            quiz,
            "Greetings to you $kin ${player.fremennikName}! What brings you to see me again?",
        )
        val icon =
            AncientRingRow.all()
                .map { it.oldIcon.internalName }
                .firstOrNull { it in player.inv }
                ?.takeUnless { player.learnedFusing }
        when (chooseTopic(canCombine = icon != null)) {
            Choice.Future -> tellFuture()
            Choice.Combine -> teachFusing(checkNotNull(icon))
            Choice.Bank -> {
                chatPlayer(quiz, "Can you bank my stuff?")
                access.ifOpenMainModal("interface.bank_depositbox")
            }
            Choice.Nothing -> {
                chatPlayer(happy, "Nothing really, I just stopped by to say hello.")
                chatNpc(happy, "Well, hello to you too!")
            }
        }
    }

    private suspend fun Dialogue.chooseTopic(canCombine: Boolean): Choice =
        if (canCombine) {
            choice4(
                "Can you tell my future?",
                Choice.Future,
                "Could you help me with combining some items?",
                Choice.Combine,
                "Can you bank my stuff?",
                Choice.Bank,
                "Nothing really.",
                Choice.Nothing,
                title = MENU_TITLE,
            )
        } else {
            choice3(
                "Can you tell my future?",
                Choice.Future,
                "Can you bank my stuff?",
                Choice.Bank,
                "Nothing really.",
                Choice.Nothing,
                title = MENU_TITLE,
            )
        }

    private suspend fun Dialogue.teachFusing(icon: String) {
        chatPlayer(quiz, "Could you help me with combining some items?")
        chatNpc(quiz, "Combining items? What items?")
        objbox(icon, "You show an icon to Peer the Seer.")
        chatPlayer(
            quiz,
            "I have this icon from a ring. I was hoping to make something new with it.",
        )
        chatNpc(quiz, "Surely a smith would be better placed to help you with that?")
        chatPlayer(
            confused,
            "Well I thought maybe you'd be able to help, given these are magic rings. The good " +
                "magic that is... not the... whatever magic it is you don't like.",
        )
        chatNpc(quiz, "Hmm... So the things you're planning to make are totally above board?")
        chatPlayer(
            quiz,
            "When you say above board, where would making new rings by combining the icons with " +
                "ancient vestiges from a long forgotten empire sit?",
        )
        chatNpc(confused, "What kind of empire?")
        chatPlayer(
            confused,
            "Er... Definitely not one known for using dark and forbidden magic.",
        )
        chatNpc(
            happy,
            "Ah, well as long as it's not one of those kinds of empires, then I see no problems.",
        )
        chatPlayer(happy, "Great!")
        chatNpc(happy, "Now it's quite simple really...")
        player.learnedFusing = true
        mesbox("Peer the Seer shows you how to combine ring icons with ancient vestiges.")
        chatPlayer(happy, "Thanks!")
        chatNpc(happy, "Not a problem.")
    }

    private suspend fun Dialogue.tellFuture() {
        // UNVERIFIED: expressions and length of the pause (wiki transcript)
        chatPlayer(quiz, "I was wondering if you could give me a reading on my future...?")
        chatNpc(
            happy,
            "Ah, you would like a prediction? I do not see that that would be so difficult... " +
                "wait a moment...",
        )
        access.ifClose()
        delay(PREDICTION_TICKS)
        val prediction = access.random.pick(PREDICTIONS)
        val pick = access.random.pick(prediction.picks)
        chatNpc(happy, "Here is your prediction: ${prediction.start} $pick${prediction.end}")
    }

    private companion object {
        private const val MENU_TITLE = "Select an option"
        private const val PREDICTION_TICKS = 3

        private val PREDICTIONS =
            listOf(
                Prediction(
                    "The enemy called",
                    listOf(
                        "fire giant",
                        "ghost",
                        "goblin",
                        "green dragon",
                        "hobgoblin",
                        "lesser demon",
                        "moss giant",
                        "ogre",
                        "skeleton",
                        "zombie",
                    ),
                    " is your lucky totem this day.",
                ),
                Prediction(
                    "The stars tell me that you should use a",
                    listOf(
                        "battleaxe",
                        "crossbow",
                        "dagger",
                        "javelin",
                        "long sword",
                        "mace",
                        "scimitar",
                        "short sword",
                        "spear",
                        "warhammer",
                    ),
                    " in combat today.",
                ),
                Prediction(
                    "The place called",
                    listOf(
                        "Al Kharid",
                        "Ardougne",
                        "Burthorpe",
                        "Canifis",
                        "Falador",
                        "Karamja",
                        "Varrock",
                        "The Wilderness",
                        "Yanille",
                    ),
                    " will be worth your time to visit.",
                ),
                Prediction(
                    "You would be wise to train the skill",
                    listOf(
                        "Agility",
                        "Cooking",
                        "Crafting",
                        "Fishing",
                        "Fletching",
                        "Herblore",
                        "Mining",
                        "Runecrafting",
                        "Smithing",
                        "Thieving",
                    ),
                    " today.",
                ),
                Prediction(
                    "The colour",
                    listOf(
                        "black",
                        "blue",
                        "brown",
                        "cyan",
                        "green",
                        "pink",
                        "purple",
                        "red",
                        "white",
                        "yellow",
                    ),
                    " will bring you luck this day.",
                ),
                Prediction(
                    "You will find luck today with the number",
                    listOf(
                        "one",
                        "two",
                        "three",
                        "four",
                        "five",
                        "six",
                        "seven",
                        "eight",
                        "nine",
                        "ten",
                    ),
                    ".",
                ),
            )
    }
}

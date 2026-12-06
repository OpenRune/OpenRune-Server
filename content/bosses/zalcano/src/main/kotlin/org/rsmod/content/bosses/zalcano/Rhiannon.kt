package org.rsmod.content.bosses.zalcano

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Rhiannon @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.zalcano_instructor") { startDialogue(it.npc) }
    }

    private suspend fun ProtectedAccess.startDialogue(npc: Npc) {
        startDialogue(npc) { rhiannonDialogue() }
    }

    private suspend fun Dialogue.rhiannonDialogue() {
        chatPlayer(neutral, "Hello.")
        chatNpc(happy, "Oh, hellow adventurer. Can I help you with anything?")
        while (true) {
            val choice =
                choice4(
                    "What is this place?",
                    1,
                    "What can I do here?",
                    2,
                    "What do I get for helping out here?",
                    3,
                    "No thanks.",
                    4,
                )
            when (choice) {
                1 -> explainPrison()
                2 -> explainFight()
                3 -> configureRewards()
                4 -> {
                    chatPlayer(neutral, "No thanks.")
                    return
                }
            }
            askAgain()
        }
    }

    private suspend fun Dialogue.explainPrison() {
        chatPlayer(neutral, "What is this place?")
        chatNpc(neutral, "This is the prison of Zalcano.")
        chatPlayer(quiz, "Zalcano?")
        chatNpc(neutral, "That's right. She's a powerful demon, one bearing an ancient curse.")
        chatPlayer(neutral, "A curse? That doesn't sound good.")
        chatNpc(
            neutral,
            "Don't worry, the curse only affects her. Because of it, her entire body has " +
                "been turned to stone.",
        )
        chatPlayer(neutral, "I see. So why is she here?")
        chatNpc(
            neutral,
            "She came to our lands long ago, before the curse had fully taken hold. We " +
                "imprisoned her here for study, so that we might learn more about her affliction.",
        )
        chatNpc(
            neutral,
            "If you want to learn more, you should be able to find a book in the Grand " +
                "Library about her.",
        )
    }

    private suspend fun Dialogue.explainFight() {
        chatPlayer(neutral, "What can I do here?")
        chatNpc(neutral, "Well we could always use some help in keeping Zalcano under control.")
        chatPlayer(quiz, "How would I do that?")
        chatNpc(
            neutral,
            "Zalcano is formed completely from stone. Because of this, normal weapons won't " +
                "work on her.",
        )
        chatNpc(
            neutral,
            "That said, when she's vulnerable, you can still do some damage to her if you " +
                "use a pickaxe.",
        )
        chatPlayer(neutral, "When she's vulnerable? How do I make her vulnerable?")
        chatNpc(
            neutral,
            "The ore found within these caverns can be rather volatile, especially when " +
                "heated. We've found that when imbued, this ore can damage her armour.",
        )
        chatNpc(
            neutral,
            "You'll want to head on in and mine the ore from the rocks around the prison. " +
                "Once you have some, you can heat it using the furnace and then imbue it " +
                "using the altar.",
        )
        chatNpc(
            neutral,
            "Once you've got some imbued ore, just give it a throw her way and she'll " +
                "definitely feel it.",
        )
    }

    private suspend fun Dialogue.configureRewards() {
        chatPlayer(neutral, "What do I get for helping out here?")
        chatNpc(
            neutral,
            "Well assuming you are successful of subduing Zalcano, she has accumulated a lot " +
                "of ores and magical runes from her time as a demon.",
        )
        chatPlayer(
            quiz,
            "Not bad, what if I didn't want these resources? Is there anything you can give " +
                "me instead?",
        )
        chatNpc(
            neutral,
            "Well we would always appreciate these resources, in exchange we could bestow " +
                "upon you our elven knowledge for mining.",
        )
        chatNpc(
            neutral,
            "We wouldn't be asking for anything special though, just the common resources " +
                "are what we require.",
        )
        val resources =
            choice2(
                "Resource focused",
                true,
                "XP Focused.",
                false,
                title = "Customise Zalcano Loot",
            )
        player.zalcanoRewardMode = if (resources) REWARD_MODE_RESOURCES else REWARD_MODE_XP
        if (resources) {
            chatNpc(
                happy,
                "We won't take any resources from your successes, the resources are all your own.",
            )
        } else {
            chatNpc(
                happy,
                "We will automatically collect the resources and bestow you with our elven " +
                    "mining knowledge.",
            )
        }
    }

    private suspend fun Dialogue.askAgain() {
        chatNpc(neutral, "Is there anything else I can help you with?")
    }

    private companion object {
        private const val REWARD_MODE_RESOURCES = 0
        private const val REWARD_MODE_XP = 1
    }
}

private var Player.zalcanoRewardMode by intVarBit("varbit.zalcano_loot_customization")

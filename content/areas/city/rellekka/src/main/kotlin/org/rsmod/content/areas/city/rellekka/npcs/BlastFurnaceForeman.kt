package org.rsmod.content.areas.city.rellekka.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The furnace itself is not in yet, so there is no fee to pay below level 60. */
class BlastFurnaceForeman : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.blast_furnace_instructor") { startDialogue(it.npc) { foreman() } }
    }

    private suspend fun Dialogue.foreman() {
        chatNpc(angry, "You! Get to work!")
        chatPlayer(quiz, "What?")
        chatNpc(quiz, "You are here to help work the blast furnace, aren't you?")
        when (
            choice3(
                "What's the blast furnace?",
                1,
                "Can I use the furnace to smelt ore?",
                2,
                "Maybe some other time.",
                3,
            )
        ) {
            1 -> {
                chatPlayer(quiz, "What's the blast furnace?")
                chatNpc(
                    happy,
                    "The blast furnace is the pinnacle of dwarven metal-processing! Ore goes in " +
                        "the top and comes out as metal bars almost at once! And it's so " +
                        "efficient it only takes half as much coal to purify it as a regular " +
                        "furnace.",
                )
            }
            2 -> smelting()
            3 -> otherTime()
        }
    }

    private suspend fun Dialogue.smelting() {
        chatPlayer(quiz, "Can I use the furnace to smelt ore?")
        chatNpc(
            neutral,
            "You can, although you'll need to find some people to work it for you as well. But " +
                "the furnace is very delicate so I charge a fee for anyone who doesn't have " +
                "level 60 smithing.",
        )
        if (access.statBase("stat.smithing") < FREE_USE_LEVEL) {
            chatPlayer(neutral, "I don't have level 60.")
            chatNpc(neutral, "Hmm, well, come back when you do.")
            return
        }
        if (!choice2("I have level 60!", true, "Maybe some other time.", false)) {
            otherTime()
            return
        }
        chatPlayer(happy, "I have level 60!")
        chatNpc(happy, "A human has level 60 smithing? How extraordinary!")
        access.publish(PlayerActivityEvent(player, "blast_furnace_permission"))
        chatNpc(
            happy,
            "Feel free to use the furnace. Remember, you only need half as much coal as with a " +
                "regular furnace.",
        )
    }

    private suspend fun Dialogue.otherTime() {
        chatPlayer(neutral, "Maybe some other time.")
        chatNpc(angry, "Well if you're not here to work, go hang around somewhere else!")
    }

    private companion object {
        const val FREE_USE_LEVEL = 60
    }
}

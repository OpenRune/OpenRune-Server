package org.rsmod.content.minigames.stealingvaluables

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.StealingValuablesHouseRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HouseOwnerScript
@Inject
constructor(
    private val houses: Houses,
    private val cycle: HouseCycle,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (house in houses.all) {
            onOpNpc1(house.ownerGameval) {
                val atHome = houses.isInside(house, it.npc.coords)
                startDialogue(it.npc) { if (atHome) chatAtHome(house) else chatOutside() }
            }
        }
        cycle.start()
    }

    // UNVERIFIED: the expressions, here and outside.
    private suspend fun Dialogue.chatAtHome(house: StealingValuablesHouseRow) {
        when (random.of(1, 5)) {
            1 -> {
                chatNpc(quiz, "Have I seen you before?")
                chatPlayer(neutral, "I don't think so... I've just got one of those faces.")
                chatNpc(neutral, "You're probably right.")
            }
            2 -> {
                chatNpc(
                    neutral,
                    "I'm rather busy at the moment. I've got to organise my cupboards of jewels.",
                )
                chatPlayer(quiz, "Want any help?")
                chatNpc(angry, "Absolutely not! You stay away from my jewels.")
            }
            3 -> {
                chatNpc(quiz, "Interested in buying a house like mine?")
                chatPlayer(sad, "Not sure I've got enough coins to do that.")
                chatNpc(laugh, "Silly me! I mistook you for one of us wealthy folk.")
                chatPlayer(angry, "Well that's rude.")
                chatNpc(happy, "You'll catch on.")
            }
            4 -> {
                chatNpc(quiz, "Hello there. Are you liking the city?")
                chatPlayer(happy, "It's beautiful!")
                chatNpc(happy, "It really is.")
            }
            else -> {
                val address = if (house.possessive == "her") "madam" else "sir"
                chatNpc(confused, "Huh? Are you an encyclopedia salesman?")
                chatPlayer(neutral, "No, $address, I'm a burglar. I burgle people.")
                chatNpc(confused, "Hmm... I think you're an encyclopedia salesman?")
                chatPlayer(
                    neutral,
                    "Not at all. I just want to ransack the place. Honestly.",
                )
                chatNpc(neutral, "Hmm... Alright then.")
            }
        }
    }

    private suspend fun Dialogue.chatOutside() {
        when (random.of(1, 4)) {
            1 -> {
                chatNpc(happy, "I've just spent so much money!")
                chatPlayer(neutral, "Good for you.")
            }
            2 -> {
                chatNpc(
                    confused,
                    "I've got something in the back of my mind telling me I should go back home.",
                )
                chatPlayer(shifty, "You don't say...")
            }
            3 -> {
                chatNpc(happy, "Lovely day for a stroll, wouldn't you say?")
                chatPlayer(happy, "It is!")
            }
            else ->
                chatNpc(
                    neutral,
                    "Sorry, but I don't have time to chat. I've got important errands to run.",
                )
        }
    }
}

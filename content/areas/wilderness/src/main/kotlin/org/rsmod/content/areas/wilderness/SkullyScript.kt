package org.rsmod.content.areas.wilderness

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SkullyScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(SKULLY) { startDialogue(it.npc) { talk() } }
        onOpNpc3(SKULLY) { startDialogue(it.npc) { totals() } }
        onOpNpc4(SKULLY) { startDialogue(it.npc) { settings() } }
    }

    private suspend fun Dialogue.talk() {
        chatNpc(happy, "Skully's the name. I mind the Wilderness loot chest. What brings you here?")
        while (true) {
            val accessOption =
                if (player.keysUnlocked) "Can I change my loot key settings?" else "Can I get loot keys?"
            when (
                choice5(
                    "How does the chest work?", 1,
                    accessOption, 2,
                    "How much loot have I claimed?", 3,
                    "Who are you?", 4,
                    "Goodbye.", 5,
                )
            ) {
                1 -> explainChest()
                2 -> {
                    chatPlayer(quiz, accessOption)
                    if (player.keysUnlocked) {
                        chatNpc(
                            neutral,
                            "You can switch keys on or off for free, or leave supplies and " +
                                "valuables on the ground.",
                        )
                        return settings()
                    }
                    if (offerKeys()) return
                }
                3 -> {
                    chatPlayer(quiz, "How much loot have I claimed?")
                    totals()
                }
                4 -> {
                    chatNpc(neutral, "I used to hunt other adventurers. Never went far without a skull over my head.")
                    chatNpc(neutral, "These days I put my storage magic to work here. Much safer for my back.")
                }
                else -> {
                    chatPlayer(neutral, "Goodbye.")
                    chatNpc(happy, "Mind those keys on your way out!")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.explainChest() {
        chatNpc(quiz, "Ever tried picking up a fallen player's loot before the next fight starts?")
        if (!player.isAnyIronman && !player.hasWildernessKill) {
            chatPlayer(neutral, "I haven't beaten another player in the Wilderness yet.")
            chatNpc(neutral, "When you do, their loot lands at your feet. Picking it all up takes time.")
        } else {
            chatPlayer(quiz, "Aye. What about it?")
        }
        chatNpc(neutral, "My enchantment whisks the loot away for safekeeping.")
        chatPlayer(quiz, "How do I get it back?")
        chatNpc(
            neutral,
            "You get a key for the loot chest instead. You can carry five, but whoever kills " +
                "you gets the keys and whatever's left in them.",
        )
        if (player.isAnyIronman) {
            chatNpc(neutral, "As an Iron player, you can look at the loot or destroy it, but you can't take it.")
        }
        chatNpc(neutral, "I'll keep a tally of what you claim and what you destroy.")
    }

    private suspend fun Dialogue.offerKeys(): Boolean {
        chatNpc(neutral, "You can already use any keys you take from another player.")
        chatNpc(neutral, "For a million coins, I can make new keys for your kills.")
        while (true) {
            when (choice3("I'll pay for that.", 1, "Not now, thanks.", 2, "Why so much?", 3)) {
                1 -> {
                    confirmPurchase()
                    return true
                }
                2 -> {
                    chatNpc(neutral, "No rush. Anything else?")
                    return false
                }
                3 -> chatNpc(neutral, "Runes aren't cheap, and getting them delivered out here costs even more.")
            }
        }
    }

    private suspend fun Dialogue.confirmPurchase() {
        chatNpc(quiz, "Are you sure? Once I've cast the enchantment, there's no refund.")
        val confirmed = choice2(
            "Yes, pay 1 million coins.", true,
            "No, I've changed my mind.", false,
            title = "Pay 1 million coins to unlock Loot Keys?",
        )
        when {
            !confirmed -> chatNpc(neutral, "Come back if you change your mind.")
            !player.unlockKeys() -> chatNpc(neutral, "You don't have a million coins with you.")
            else -> chatNpc(happy, "All set! Your Wilderness kills will give you loot keys now.")
        }
    }

    private suspend fun Dialogue.totals() {
        val claimed = if (player.keysClaimed == 1) "1 key" else "${player.keysClaimed} keys"
        val destroyed = when (player.lootDestroyed) {
            0L -> "You haven't destroyed any loot of value."
            player.lootClaimed -> "You destroyed the lot."
            else -> "You destroyed ${"%,d".format(player.lootDestroyed)} gp worth of it."
        }
        chatNpc(neutral, "You've claimed $claimed worth ${"%,d".format(player.lootClaimed)} gp. $destroyed")
    }

    private suspend fun Dialogue.settings() {
        if (!player.keysUnlocked) {
            chatNpc(neutral, "You can't change these settings until you've bought loot keys.")
            return
        }
        while (true) {
            when (
                choice4(
                    if (player.keysEnabled) "Turn loot keys off." else "Turn loot keys on.", 1,
                    if (player.dropSupplies) "Send food to loot key." else "Drop food to floor.", 2,
                    if (player.dropValuables) "Send valuables to loot key." else "Drop valuables to floor.", 3,
                    "Change valuable item threshold.", 4,
                )
            ) {
                1 -> {
                    player.keysEnabled = !player.keysEnabled
                    val message = if (player.keysEnabled) {
                        "I'll make keys for your kills again."
                    } else {
                        "Loot will stay on the floor. You'll still get any keys your opponent carried."
                    }
                    chatNpc(neutral, message)
                }
                2 -> {
                    player.dropSupplies = !player.dropSupplies
                    val destination = if (player.dropSupplies) "on the floor" else "in your loot keys"
                    chatNpc(neutral, "Food and potions will go $destination.")
                }
                3 -> {
                    player.dropValuables = !player.dropValuables
                    val destination = if (player.dropValuables) "on the floor" else "in your loot keys"
                    chatNpc(neutral, "Valuable items will go $destination.")
                }
                4 -> {
                    chatNpc(quiz, "Your threshold is ${"%,d".format(player.valuableThreshold)} gp. What should it be?")
                    val threshold = access.countDialog()
                    if (threshold == player.valuableThreshold) {
                        chatNpc(neutral, "That's what it was already!")
                    } else if (threshold >= 0) {
                        player.valuableThreshold = threshold
                        chatNpc(neutral, "Items worth ${"%,d".format(threshold)} gp or more now count as valuable.")
                    }
                }
            }
        }
    }

    private companion object {
        const val SKULLY = "npc.wildy_hub_refugee1"
    }
}

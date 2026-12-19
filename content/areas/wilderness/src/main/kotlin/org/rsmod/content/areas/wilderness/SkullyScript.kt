package org.rsmod.content.areas.wilderness

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal const val SKULLY = "npc.wildy_hub_refugee1"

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
                        chatNpc(neutral, "You can switch keys off and on again for free.")
                        chatNpc(neutral, "I can leave food and potions where they fall, ready to use.")
                        chatNpc(neutral, "I can leave valuables there too. You decide what counts as valuable.")
                        return settings()
                    }
                    if (offerKeys()) return
                }
                3 -> {
                    chatPlayer(quiz, "How much loot have I claimed?")
                    totals()
                }
                4 -> tellStory()
                else -> {
                    chatPlayer(neutral, "Goodbye.")
                    chatNpc(happy, "Mind those keys on your way out!")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.tellStory() {
        chatPlayer(quiz, "Who were you before you took charge of this chest?")
        chatNpc(neutral, "A hunter. Monsters at first, until I found more interesting prey.")
        chatNpc(neutral, "I made a tidy fortune fighting adventurers in the Wilderness.")
        chatNpc(happy, "Most folks saw the skull before they saw my face. The name stuck.")
        chatPlayer(quiz, "What happened to you?")
        chatNpc(neutral, "Even a good hunter leaves tracks.")
        chatNpc(neutral, "I had a hideout near the Bone Yard. Came home one day to find it in ashes.")
        chatNpc(neutral, "I was still staring at the ruins when a spear caught me in the back.")
        chatPlayer(shocked, "How did you survive that?")
        chatNpc(happy, "A ring of life. Best investment I ever made!")
        chatNpc(sad, "I lost everything else. My back still aches when it rains.")
        chatNpc(neutral, "Ferox gave me a place here, and my old storage spells gave me a job.")
        chatPlayer(quiz, "Why stay in the Wilderness after all that?")
        chatNpc(laugh, "And miss all the excitement to mind a shop somewhere?")
        chatNpc(neutral, "Enough of my adventures. Anything else I can help with?")
    }

    private suspend fun Dialogue.explainChest() {
        chatNpc(quiz, "Ever won a fight out there, then had to scramble to pick up all the loot?")
        if (!player.isAnyIronman && !player.hasWildernessKill) {
            chatPlayer(neutral, "I haven't killed another player in the Wilderness.")
            chatNpc(
                neutral,
                "Ah. Well, the loot ends up on the ground. Not much fun sorting it with " +
                    "someone on your heels.",
            )
        } else {
            chatPlayer(neutral, "Yes, and I'd rather not hang about out there.")
        }
        chatNpc(happy, "My enchantment tucks it all away in a pocket of another dimension.")
        chatPlayer(quiz, "How am I meant to reach it there?")
        chatNpc(neutral, "You get a key instead. Take it to a loot chest to get at your haul.")
        chatPlayer(worried, "Is it safe there? What if I lose the key?")
        chatNpc(neutral, "The loot stays put, but without the key you've no way back in.")
        chatNpc(
            shifty,
            "Carry up to five if you like, but that skull over your head gives the game away. " +
                "Whoever kills you gets your keys.",
        )
        chatPlayer(quiz, "So if I kill someone carrying a key, I can use their key here?")
        chatNpc(shifty, "Aye. The chest opens for the key, not the name of its last owner.")
        if (player.isAnyIronman) {
            chatNpc(
                neutral,
                "As an Iron player you can inspect the loot or destroy it, but you can't take it.",
            )
        } else {
            chatNpc(neutral, "Ask me any time and I'll tell you what your takings were worth.")
            chatNpc(neutral, "You can also tell the chest to destroy anything you don't want.")
        }
        chatNpc(happy, "Mind you, I rescue the food. No sense wasting a good pie.")
        chatNpc(
            neutral,
            "Found keys work for free. There's a one-off fee if you want me to make keys " +
                "for your own kills.",
        )
    }

    private suspend fun Dialogue.offerKeys(): Boolean {
        chatNpc(neutral, "You can already use any keys you take from another player.")
        chatNpc(neutral, "For a million coins, I can make new keys for your kills.")
        while (true) {
            when (choice3("I'll pay for that.", 1, "Not now, thanks.", 2, "Why so much?", 3)) {
                1 -> {
                    chatPlayer(neutral, "I'll pay for the enchantment.")
                    confirmPurchase()
                    return true
                }
                2 -> {
                    chatPlayer(neutral, "Not now, thanks.")
                    chatNpc(neutral, "No rush. Anything else?")
                    return false
                }
                3 -> explainPrice()
            }
        }
    }

    private suspend fun Dialogue.explainPrice() {
        chatPlayer(shocked, "How much did you say?")
        chatNpc(neutral, "One million coins.")
        chatPlayer(quiz, "Why does a single spell cost so much?")
        chatNpc(neutral, "It's the runes. Try finding a courier willing to bring them out here!")
        chatNpc(neutral, "Once I've paid for delivery there's barely enough left for a beer.")
        chatPlayer(quiz, "Doesn't the beer cost a fortune to bring here too?")
        chatNpc(shifty, "The barman brews it himself. Best not to ask what goes in the barrel.")
        chatNpc(happy, "For two coins a pint, I'm not complaining.")
        chatNpc(neutral, "Anyway, it's a million for the enchantment. Still interested?")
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
        if (player.keysClaimed == 0 && player.lootClaimed == 0L) {
            chatNpc(neutral, "You haven't claimed a key yet, so your total is 0 gp.")
            return
        }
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
}

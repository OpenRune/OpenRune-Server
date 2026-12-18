package org.rsmod.content.areas.wilderness

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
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
        chatNpc(neutral, "I look after the loot chest. How can I help?")
        when (
            choice4(
                "How do loot keys work?", 1,
                if (player.keysUnlocked) "Change my loot key settings." else "Unlock loot keys.", 2,
                "How much loot have I claimed?", 3,
                "Nothing, thanks.", 4,
            )
        ) {
            1 -> {
                chatNpc(neutral, "I can put your spoils from player kills into a single key. Bring it to a loot chest to claim the items.")
                chatNpc(neutral, "You can carry five. If someone kills you, they get your keys, even if they haven't paid me.")
                settings()
            }
            2 -> settings()
            3 -> totals()
        }
    }

    private suspend fun Dialogue.totals() {
        chatNpc(
            neutral,
            "You've claimed ${player.keysClaimed} loot keys worth ${"%,d".format(player.lootClaimed)} gp " +
                "and destroyed ${"%,d".format(player.lootDestroyed)} gp worth of loot.",
        )
    }

    private suspend fun Dialogue.settings() {
        if (!player.keysUnlocked) {
            chatNpc(neutral, "Any key you find works here. To get new keys for your kills, you'll need to pay me 1,000,000 coins just once.")
            if (!choice2("Pay 1,000,000 coins.", true, "Not now.", false)) return
            if (!player.unlockKeys()) {
                chatNpc(neutral, "You'll need a million coins in your inventory.")
                return
            }
            chatNpc(happy, "Loot keys are now enabled. You can change these settings for free.")
        }
        while (true) {
            when (
                choice5(
                    if (player.keysEnabled) "Turn loot keys off." else "Turn loot keys on.", 1,
                    if (player.dropSupplies) "Store food and potions." else "Drop food and potions.", 2,
                    if (player.dropValuables) "Store valuables." else "Drop valuables.", 3,
                    "Change valuable item threshold (${"%,d".format(player.valuableThreshold)} gp).", 4,
                    "Done.", 5,
                )
            ) {
                1 -> player.keysEnabled = !player.keysEnabled
                2 -> player.dropSupplies = !player.dropSupplies
                3 -> player.dropValuables = !player.dropValuables
                4 -> {
                    val threshold = access.countDialog("Drop items worth at least how many coins?")
                    if (threshold >= 0) player.valuableThreshold = threshold
                }
                else -> return
            }
        }
    }

    private companion object {
        const val SKULLY = "npc.wildy_hub_refugee1"
    }
}

package org.rsmod.content.areas.city.ardougne.npcs

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Buys silk by haggling. Asking 120 first is what gets him up to 60 a piece. */
class SilkMerchant : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(SILK_MERCHANT) { startDialogue(it.npc) { silkMerchant() } }
        onOpNpcU(SILK_MERCHANT) {
            if (it.objType.gameval == SILK) {
                startDialogue(it.npc) { silkMerchant() }
            } else {
                mes("Nothing interesting happens.")
            }
        }
    }

    private suspend fun Dialogue.silkMerchant() {
        if (SILK !in player.inv) {
            chatNpc(neutral, "I buy silk. If you ever want to sell any silk, bring it here.")
            return
        }
        chatPlayer(happy, "Hello. I have some fine silk from far away to sell to you.")
        chatNpc(
            quiz,
            "Ah I may be interested in that. What sort of price were you looking at per piece of " +
                "silk?",
        )
        when (choice4("20 coins.", 20, "80 coins.", 80, "120 coins.", 120, "200 coins.", 200)) {
            20 -> {
                chatPlayer(neutral, "20 coins.")
                chatNpc(happy, "Ok suits me.")
                sell(20)
            }
            80 -> askEighty()
            120 -> askOneTwenty()
            200 -> {
                chatPlayer(neutral, "200 coins.")
                chatNpc(
                    angry,
                    "Don't be ridiculous! That is far too much. You insult me with that price.",
                )
            }
        }
    }

    private suspend fun Dialogue.askEighty() {
        chatPlayer(neutral, "80 coins.")
        chatNpc(shocked, "80 coins? That's a bit steep! How about 40 coins?")
        when (
            choice3(
                "Ok, 40 sounds good.",
                40,
                "50, and that's my final price.",
                50,
                "No, that is not enough.",
                0,
            )
        ) {
            40 -> {
                chatPlayer(happy, "Ok, 40 sounds good.")
                sell(40)
            }
            50 -> {
                chatPlayer(neutral, "50, and that's my final price.")
                chatNpc(happy, "Done.")
                sell(50)
            }
            0 -> chatPlayer(neutral, "No, that is not enough.")
        }
    }

    private suspend fun Dialogue.askOneTwenty() {
        chatPlayer(neutral, "120 coins.")
        chatNpc(neutral, "You'll never get that much for it. I'll be generous and give you 50 for it.")
        when (
            choice3(
                "Ok, I guess 50 will do.",
                50,
                "I'll give it to you for 60.",
                60,
                "No, that is not enough.",
                0,
            )
        ) {
            50 -> {
                chatPlayer(neutral, "Ok, I guess 50 will do.")
                sell(50)
            }
            60 -> {
                chatPlayer(neutral, "I'll give it to you for 60.")
                chatNpc(neutral, "You drive a hard bargain, but I guess that will have to do.")
                sell(60)
            }
            0 -> chatPlayer(neutral, "No, that is not enough.")
        }
    }

    private fun Dialogue.sell(price: Int) {
        val silk = player.inv.count(SILK)
        if (silk > 0 && player.invExchange(mapOf(SILK to silk), "obj.coins", silk * price)) {
            access.publish(PlayerActivityEvent(player, "silk_sold:$price", silk))
        }
    }

    private companion object {
        const val SILK_MERCHANT = "npc.silk_merchant_ardougne"
        const val SILK = "obj.silk"
    }
}

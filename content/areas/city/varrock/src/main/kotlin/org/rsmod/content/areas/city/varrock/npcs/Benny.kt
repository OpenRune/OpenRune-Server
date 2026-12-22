package org.rsmod.content.areas.city.varrock.npcs

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Benny : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.qip_soa_newspaperseller") { startDialogue(it.npc) { benny() } }
    }

    private suspend fun Dialogue.benny() {
        when (
            choice4(
                "Can I have a newspaper, please?",
                1,
                "How much does a paper cost?",
                2,
                "Varrock Herald? Never heard of it.",
                3,
                "Anything interesting in there?",
                4,
            )
        ) {
            1 -> {
                chatPlayer(happy, "Can I have a newspaper, please?")
                chatNpc(happy, "Certainly, Guv. That'll be $PRICE coins, please.")
            }
            2 -> {
                chatPlayer(quiz, "How much does a paper cost?")
                chatNpc(happy, "Just $PRICE coins! An absolute bargain! Want one?")
            }
            3 -> {
                chatPlayer(quiz, "Varrock Herald? Never heard of it.")
                chatNpc(
                    happy,
                    "For the illiterate amongst us, I shall elucidate. The Varrock Herald is a " +
                        "new newspaper. It is edited, printed and published by myself, Benny " +
                        "Gutenberg, and each edition promises to enthrall the reader with",
                )
                chatNpc(
                    happy,
                    "captivating material! Now, can I interest you in buying one for a mere " +
                        "$PRICE coins?",
                )
            }
            4 -> {
                chatPlayer(quiz, "Anything interesting in there?")
                chatNpc(
                    happy,
                    "Of course there is, mate. Packed full of thought provoking insights, " +
                        "contentious interviews and celebrity scandalmongering! An excellent " +
                        "read and all for just $PRICE coins! Want one?",
                )
            }
        }
        offerPaper()
    }

    private suspend fun Dialogue.offerPaper() {
        if (player.inv.count("obj.coins") < PRICE) {
            chatPlayer(sad, "Maybe when I've got more money on me.")
            chatNpc(neutral, "Well, no cash, no paper. Live in ignorance.")
            return
        }
        if (!choice2("Sure, here you go...", true, "No, thanks.", false)) {
            chatPlayer(neutral, "No, thanks.")
            chatNpc(neutral, "Okay, suit yourself. Plenty more fish in the sea.")
            return
        }
        chatPlayer(happy, "Sure, here you go...")
        if (!player.invExchange(mapOf("obj.coins" to PRICE), "obj.qip_soa_newspaper1")) {
            access.mes("You don't have enough inventory space.")
        }
    }

    private companion object {
        const val PRICE = 50
    }
}

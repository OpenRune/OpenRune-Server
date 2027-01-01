package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ReloboBlinyo @Inject constructor(private val priceGuide: PriceGuide) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.ge_expert_logs") { startDialogue(it.npc) { reloboBlinyo() } }
        onOpNpc3("npc.ge_expert_logs") { showPrices() }
    }

    private fun ProtectedAccess.showPrices() =
        with(priceGuide) { openPriceGuide("inv.smithing_mithril6", "Logs") }

    private suspend fun Dialogue.reloboBlinyo() {
        chatNpc(happy, "Hello, my friend. Would you like me to show you the prices of logs?")
        val topic =
            choice3(
                "You look like you've travelled a fair distance.",
                Topic.Home,
                "Okay, show me the prices of logs.",
                Topic.Prices,
                "Sorry, I need to be making tracks.",
                Topic.Leave,
            )
        if (topic != Topic.Home) {
            answer(topic)
            return
        }
        home()
        answer(
            choice2(
                "Okay, show me the prices of logs.",
                Topic.Prices,
                "Sorry, I need to be making tracks.",
                Topic.Leave,
            )
        )
    }

    private suspend fun Dialogue.home() {
        chatPlayer(neutral, "You look like you've travelled a fair distance.")
        chatNpc(quiz, "What gave me away?")
        chatPlayer(neutral, "I don't mean to be rude, but the clothing and hair, for starters.")
        chatNpc(
            happy,
            "Ah, yes. I'm from Shilo Village on Karamja, it's a style I've had since I was little.",
        )
        chatPlayer(quiz, "Then tell me, why are you so far from home?")
        chatNpc(
            happy,
            "This Grand Exchange! Isn't it marvellous! I've never seen anything like it in my life.",
        )
        chatNpc(
            neutral,
            "My people were saddened when I chose to leave home and travel here, but I hope to " +
                "make some serious profit, then return to my tribe.",
        )
        chatPlayer(quiz, "So, what are you selling?")
        chatNpc(
            happy,
            "Logs! Of all kinds! That's my plan, at least. Living in the jungle as we do, my " +
                "people understand exotic wood very well indeed.",
        )
    }

    private suspend fun Dialogue.answer(topic: Topic) {
        when (topic) {
            Topic.Prices -> {
                chatPlayer(neutral, "Okay, show me the prices of logs.")
                access.showPrices()
            }
            Topic.Leave -> {
                chatPlayer(neutral, "Sorry, I need to be making tracks.")
                chatNpc(happy, "Okay, nice talking to you!")
            }
            Topic.Home -> {}
        }
    }

    private enum class Topic {
        Home,
        Prices,
        Leave,
    }
}

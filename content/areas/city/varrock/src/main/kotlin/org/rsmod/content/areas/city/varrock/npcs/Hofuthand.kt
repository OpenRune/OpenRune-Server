package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Hofuthand @Inject constructor(private val priceGuide: PriceGuide) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.ge_expert_combat") { startDialogue(it.npc) { hofuthand() } }
        onOpNpc3("npc.ge_expert_combat") { showPrices() }
    }

    private fun ProtectedAccess.showPrices() =
        with(priceGuide) { openPriceGuide("inv.xbows_grapple_inv", "Weapons and Armour") }

    // His auto-charging option is missing because the bank cannot charge items on withdrawal yet.
    private suspend fun Dialogue.hofuthand() {
        chatPlayer(happy, "Hello!")
        chatNpc(
            confused,
            "What? Oh, hello. I was deep in thought. Did you want me to show you the prices of " +
                "weapons and armour?",
        )
        val topic =
            choice3(
                "You seem a bit flustered.",
                Topic.Flustered,
                "Yes, show me the prices of weapons and armour.",
                Topic.Prices,
                "I'll leave you alone.",
                Topic.Leave,
            )
        if (topic != Topic.Flustered) {
            answer(topic)
            return
        }
        flustered()
        answer(
            choice2(
                "Yes, show me the prices of weapons and armour.",
                Topic.Prices,
                "I'll leave you alone.",
                Topic.Leave,
            )
        )
    }

    private suspend fun Dialogue.flustered() {
        chatPlayer(quiz, "You seem a bit flustered.")
        chatNpc(
            neutral,
            "Sorry, I'm just deep in thought. I'm waiting for many deals to complete today.",
        )
        chatPlayer(quiz, "What sort of things are you selling?")
        chatNpc(
            happy,
            "Good old weapons and armour! My people - dwarves, you understand - are hoping I can " +
                "trade with humans.",
        )
        chatPlayer(happy, "It looks like you've come to the right place for that.")
        chatNpc(happy, "I have indeed, my friend. Now, can I help you?")
    }

    private suspend fun Dialogue.answer(topic: Topic) {
        when (topic) {
            Topic.Prices -> {
                chatPlayer(happy, "Yes, show me the prices of weapons and armour.")
                access.showPrices()
            }
            Topic.Leave -> {
                chatPlayer(neutral, "I'll leave you alone.")
                chatNpc(neutral, "Thank you, I have much on my mind.")
            }
            Topic.Flustered -> {}
        }
    }

    private enum class Topic {
        Flustered,
        Prices,
        Leave,
    }
}

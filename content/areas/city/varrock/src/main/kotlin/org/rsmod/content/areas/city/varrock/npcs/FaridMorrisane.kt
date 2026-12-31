package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FaridMorrisane @Inject constructor(private val priceGuide: PriceGuide) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.ge_expert_ores") { startDialogue(it.npc) { faridMorrisane() } }
        onOpNpc3("npc.ge_expert_ores") { showPrices() }
    }

    private fun ProtectedAccess.showPrices() =
        with(priceGuide) { openPriceGuide("inv.smithing_mithril3", "Ores and Bars") }

    private suspend fun Dialogue.faridMorrisane() {
        chatPlayer(happy, "Hello, little boy.")
        chatNpc(
            angry,
            "I would prefer it if you didn't speak to me in such a manner. I'll have you know " +
                "I'm an accomplished merchant.",
        )
        val topic =
            choice3(
                "Calm down, junior.",
                Topic.Tease,
                "Can you show me the prices of ores and bars?",
                Topic.Prices,
                "I best go and speak with someone more my height.",
                Topic.Leave,
            )
        if (topic != Topic.Tease) {
            answer(topic)
            return
        }
        tease()
        answer(
            choice2(
                "Can you show me the prices of ores and bars?",
                Topic.Prices,
                "I best go and speak with someone more my height.",
                Topic.Leave,
            )
        )
    }

    private suspend fun Dialogue.tease() {
        chatPlayer(happy, "Calm down, junior.")
        chatNpc(angry, "Don't tell me to calm down! And don't call me 'junior'.")
        chatNpc(
            angry,
            "I'll have you know I am Farid Morrisane, son of Ali Morrisane, the world's greatest " +
                "merchant!",
        )
        chatPlayer(quiz, "Then why are you here and not him?")
        chatNpc(
            neutral,
            "My dad has given me the responsibility of expanding our business here.",
        )
        chatPlayer(
            laugh,
            "And you're up to the task? What a grown up boy you are! Mummy and daddy must be " +
                "very pleased!",
        )
        chatNpc(
            angry,
            "Look, ${if (hasBodyTypeA()) "mate" else "darling"} - I may be young, I may be short, " +
                "but I'm a respected merchant around here and don't have time to deal with " +
                "simpletons like you.",
        )
    }

    private suspend fun Dialogue.answer(topic: Topic) {
        when (topic) {
            Topic.Prices -> {
                chatPlayer(quiz, "Can you show me the prices of ores and bars?")
                access.showPrices()
            }
            Topic.Leave -> {
                chatPlayer(neutral, "I best go and speak with someone more my height.")
                chatNpc(
                    angry,
                    "Then I shall not stop you, ${if (hasBodyTypeA()) "mister" else "miss"}. I've " +
                        "too much work to do.",
                )
            }
            Topic.Tease -> {}
        }
    }

    private fun Dialogue.hasBodyTypeA(): Boolean =
        player.appearance.bodyType == Constants.bodytype_a

    private enum class Topic {
        Tease,
        Prices,
        Leave,
    }
}

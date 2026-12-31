package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.skills.herblore.decanting.DecantingService
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BobBarter
@Inject
constructor(private val decanting: DecantingService, private val priceGuide: PriceGuide) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.ge_expert_herbs") { startDialogue(it.npc) { bobBarter(it.npc) } }
        onOpNpc3("npc.ge_expert_herbs") { showPrices() }
        onOpNpc4("npc.ge_expert_herbs") { startDialogue(it.npc) { decant(it.npc) } }
    }

    private fun ProtectedAccess.showPrices() =
        with(priceGuide) { openPriceGuide("inv.smithing_mithril5", "Herbs and Potions") }

    private suspend fun Dialogue.decant(npc: Npc) = with(decanting) { decantPotions(npc) }

    private suspend fun Dialogue.bobBarter(npc: Npc) {
        chatNpc(
            happy,
            "Hello, chum, fancy buyin' some designer jewellery? They've come all the way from " +
                "Ardougne! Most pukka!",
        )
        chatPlayer(neutral, "Erm, no. I'm all set, thanks.")
        chatNpc(
            happy,
            "Okay, chum, so what can I do for you? I can tell you the very latest herb & potion " +
                "prices, or perhaps I could help you decant your potions.",
        )
        val topic =
            choice4(
                "Who are you?",
                Topic.Introduction,
                "Can you show me the prices for herbs and potions?",
                Topic.Prices,
                "Can you decant things for me?",
                Topic.Decant,
                "I'll leave you to it.",
                Topic.Leave,
            )
        if (topic != Topic.Introduction) {
            answer(npc, topic)
            return
        }
        introduction()
        answer(
            npc,
            choice3(
                "Can you show me the prices for herbs and potions?",
                Topic.Prices,
                "Can you decant things for me?",
                Topic.Decant,
                "I'll leave you to it.",
                Topic.Leave,
            ),
        )
    }

    private suspend fun Dialogue.introduction() {
        chatPlayer(quiz, "Who are you?")
        chatNpc(happy, "Why, I'm Bob! Your friendly seller of smashin' goods!")
        chatPlayer(quiz, "So what do you have to sell?")
        chatNpc(
            shifty,
            "Oh, not much at the moment. Cuz, ya know, business being so well and cushie.",
        )
        chatPlayer(confused, "You don't really look like you're being so successful.")
        chatNpc(
            angry,
            "You plonka! It's all a show, innit! If I let people knows I'm in good business " +
                "they'll want a share of the moolah!",
        )
        chatPlayer(bored, "You conveniently have a response for everything.")
        chatNpc(happy, "That's the Ardougne way, my friend.")
    }

    private suspend fun Dialogue.answer(npc: Npc, topic: Topic) {
        when (topic) {
            Topic.Prices -> {
                chatPlayer(quiz, "Can you show me the prices for herbs and potions?")
                access.showPrices()
            }
            Topic.Decant -> {
                chatPlayer(quiz, "Can you decant things for me?")
                decant(npc)
            }
            Topic.Introduction,
            Topic.Leave -> {}
        }
    }

    private enum class Topic {
        Introduction,
        Prices,
        Decant,
        Leave,
    }
}

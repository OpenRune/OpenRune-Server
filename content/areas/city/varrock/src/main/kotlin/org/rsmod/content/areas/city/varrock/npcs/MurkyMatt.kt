package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.travel.jewellery.JewelleryCombiner
import org.rsmod.content.travel.jewellery.JewelleryCombiner.Result
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MurkyMatt
@Inject
constructor(private val priceGuide: PriceGuide, private val combiner: JewelleryCombiner) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.ge_expert_runes") { startDialogue(it.npc) { murkyMatt() } }
        onOpNpc3("npc.ge_expert_runes") { showPrices() }
        onOpNpc4("npc.ge_expert_runes") { startDialogue(it.npc) { combineJewellery() } }
    }

    private fun ProtectedAccess.showPrices() =
        with(priceGuide) { openPriceGuide("inv.smithing_mithril4", "Runes") }

    private suspend fun Dialogue.murkyMatt() {
        chatNpc(
            shifty,
            "Arrr, what is it that ye be wantin? I can tell ye all about the prices of runes, or " +
                "perhaps I could combine the charges on yer teleport jewellery.",
        )
        val topic =
            choice5(
                "What's a pirate doing here?",
                Topic.Pirate,
                "Tell me about the prices of runes.",
                Topic.Prices,
                "Combine the charges on my teleport jewellery, please.",
                Topic.Jewellery,
                "I hear you deal in rings of forging?",
                Topic.Forging,
                "I got to go, erm, swab some decks! Yarr!",
                Topic.Leave,
            )
        if (topic != Topic.Pirate) {
            answer(topic)
            return
        }
        pirate()
        answer(
            choice3(
                "Tell me about the prices of runes.",
                Topic.Prices,
                "Combine the charges on my teleport jewellery, please.",
                Topic.Jewellery,
                "I got to go, erm, swab some decks! Yarr!",
                Topic.Leave,
            )
        )
    }

    private suspend fun Dialogue.answer(topic: Topic) {
        when (topic) {
            Topic.Prices -> {
                chatPlayer(quiz, "Tell me about the prices of runes.")
                access.showPrices()
            }
            Topic.Jewellery -> {
                chatPlayer(quiz, "Combine the charges on my teleport jewellery, please.")
                combineJewellery()
            }
            Topic.Forging -> ringsOfForging()
            Topic.Leave -> leave()
            Topic.Pirate -> {}
        }
    }

    private suspend fun Dialogue.combineJewellery() {
        when (combiner.combineAll(player)) {
            Result.Done -> chatNpc(happy, "Arr, all done.")
            Result.Nothing -> chatNpc(sad, "Arrr, ye've got nothing that I can combine.")
            Result.NeedsFountain ->
                chatNpc(
                    sad,
                    "Arrr, ye've nothing I can combine. Maybe ye needs to take yer stuff up to " +
                        "the Wilderness and charge it on the Fountain of Rune. It be more " +
                        "powerful than me.",
                )
            Result.ShortOfSpace ->
                chatNpc(sad, "Arrr, I think ye be a bit short of inventory space.")
        }
    }

    private suspend fun Dialogue.ringsOfForging() {
        chatPlayer(quiz, "I hear you deal in rings of forging?")
        if (!RingsOfForging.hasRubyRing(player)) {
            chatNpc(happy, "Arrrr, bring me yer ruby rings to enchant. ")
            return
        }
        if (!RingsOfForging.canAfford(player)) {
            chatNpc(happy, "Arrrr, but they arrre ${RingsOfForging.PRICE}gp per ring. ")
            return
        }
        chatNpc(
            happy,
            "Arrr, ${RingsOfForging.PRICE}gp per ring. How many would ye like me to enchant?",
        )
        val requested = access.countDialog("How many rings of forging?")
        val enchanted = RingsOfForging.enchant(player, requested)
        if (enchanted == 0) {
            chatNpc(sad, "Arrr, be seeing ya.")
            return
        }
        val coins = enchanted * RingsOfForging.PRICE
        access.mes(
            if (enchanted == 1) {
                "You exchange 1 ruby ring and $coins coins for 1 ring of forging."
            } else {
                "You exchange $enchanted ruby rings and $coins coins for $enchanted rings of forging."
            }
        )
        access.soundSynth("synth.enchant_ruby_ring")
        chatNpc(happy, "Arrr, pleasure doin' business with ya.")
    }

    private suspend fun Dialogue.pirate() {
        chatPlayer(quiz, "What's a pirate doing here?")
        chatNpc(angry, "By my sea-blistered skin, I could ask the same of you!")
        chatPlayer(confused, "But... I'm not a pirate?")
        chatNpc(
            quiz,
            "No? Then what's that smell? The smell o' someone spent too long at sea without a bath!",
        )
        chatPlayer(neutral, "I think that's probably you.")
        chatNpc(
            laugh,
            "Har har har! We've got a stern landlubber 'ere! Well, let me tell ye, I'm here for " +
                "the Grand Exchange! Gonna cash in me loot!",
        )
        chatPlayer(
            quiz,
            "Don't you just want to sell it in a shop or trade it to someone specific?",
        )
        chatNpc(
            happy,
            "By my wave-battered bones! Not when I can sell to the whole world from this very spot!",
        )
        if (QuestRequirements.hasCompleted(player, "quest_lunardiplomacy")) {
            murkyPat()
        }
    }

    private suspend fun Dialogue.murkyPat() {
        chatPlayer(
            angry,
            "You pirates are nothing but trouble! Why, once I travelled to Lunar Isle with a " +
                "bunch of your type, and spent days sailing around in circles!",
        )
        chatNpc(happy, "Then ye must know me brother! Murky Pat!")
        chatPlayer(confused, "Hmmm. Not so sure I remember him.")
        val person = if (player.appearance.bodyType == Constants.bodytype_a) "guy" else "gal"
        chatNpc(
            happy,
            "Well, 'e be on that ship for sure. And I remember 'im tellin' me about some $person " +
                "like ye, getting all mixed up with curses and cabin boys.",
        )
        chatPlayer(happy, "Yes! That was me!")
        chatNpc(shifty, "Ye sure be a different character.")
    }

    private suspend fun Dialogue.leave() {
        chatPlayer(happy, "I got to go, erm, swab some decks! Yarr!")
        chatNpc(
            angry,
            "Defer your speech right there! Quit this derogatory and somewhat narrow-minded " +
                "allusion that all folks of sea voyage are only concerned with washing the decks, " +
                "looking after parrots and drinking rum. I'll have ye",
        )
        chatNpc(angry, "know there is much more to a pirate than meets the eye.")
        chatPlayer(happy, "Aye-aye, captain!")
        chatNpc(angry, "...")
        chatPlayer(happy, "Oh, come on! Lighten up!")
    }

    private enum class Topic {
        Pirate,
        Prices,
        Jewellery,
        Forging,
        Leave,
    }
}

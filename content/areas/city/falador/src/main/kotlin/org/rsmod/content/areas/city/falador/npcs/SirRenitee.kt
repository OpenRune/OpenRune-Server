package org.rsmod.content.areas.city.falador.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.player.stat.basePrayerLvl
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private enum class Crest(val title: String, val reply: String, val price: Int = 5_000) {
    Arrav(
        "Shield of Arrav",
        "Ah yes, the shield that you helped to retrieve. You have certainly earned the right to " +
            "wear its symbol.",
    ),
    Asgarnia(
        "Asgarnia",
        "Ah, splendid, splendid. There is no better symbol than that of our fair land!",
    ),
    Dorgeshuun(
        "Dorgeshuun symbol",
        "Ah yes, our new neighbours under Lumbridge. I hear you were the one who made contact " +
            "with them, jolly good.",
    ),
    Dragon(
        "Dragon",
        "I see you are a mighty dragon-slayer! You have certainly earned the right to wear a " +
            "dragon symbol.",
    ),
    Fairy("Fairy", "Hmm, mmm, yes, everyone likes pretty fairies."),
    Guthix(
        "Guthix",
        "Guthix, god of balance! I'm a Saradominist myself, you know, but we all find meaning in " +
            "our way, what?",
    ),
    Ham(
        "HAM",
        "Hmm, I'm not sure I like that HAM group, their beliefs are a little extreme for me. But " +
            "if that's what you want.",
    ),
    Horse(
        "Horse",
        "Ah, I see you've brought a toy horse for me to see. An interesting beast. Certainly you " +
            "can use that as your crest if you like, although it seems a bit strange to me.",
    ),
    Jogre("Jogre", "A Jungle Ogre, eh? Odd beast, very odd."),
    Kandarin("Kandarin", "Our neighbours in the west? Very good, very good."),
    Misthalin("Misthalin", "Ah, the fair land of Lumbridge and Varrock."),
    Money(
        "Money",
        "Thank you very much! You may now use a money-bag as your symbol.",
        price = 500_000,
    ),
    Saradomin(
        "Saradomin",
        "Ah, the great god Saradomin! May he smile on your house as you adorn it with his symbol!",
    ),
    Varrock("Varrock", "Ah, Varrock, a fine city!"),
    Zamorak(
        "Zamorak",
        "The god of Chaos? It is a terrible thing to worship that evil being. But if that is " +
            "what you wish...",
    ),
    Skull("Skull", "Of... of course you can have a skull symbol!"),
}

/** Keeps family crests. His paintings wait for player-owned houses. */
class SirRenitee : PluginScript() {
    private var Player.crestId by intVarBit("varbit.falador_family_crest_id")

    override fun ScriptContext.startup() {
        onOpNpc1("npc.poh_herald_of_falador") { startDialogue(it.npc) { renitee() } }
    }

    private suspend fun Dialogue.renitee() {
        chatNpc(quiz, "Hmm? What's that, young one? What can I do for you?")
        chatPlayer(quiz, "I don't know, what can you do for me?")
        chatNpc(
            neutral,
            "Hmm, well, mmm, do you have a family crest? I keep track of every Gielinor family, " +
                "you know, so I might be able to find yours.",
        )
        if (!choice2("Can you see if I have a family crest?", true, "No thanks.", false)) {
            chatPlayer(neutral, "No thanks.")
            return
        }
        chatPlayer(quiz, "Can you see if I have a family crest?")
        chatNpc(quiz, "What is your name?")
        chatPlayer(neutral, "${player.displayName}.")
        chatNpc(neutral, "Mmm, ${player.displayName}, let me see...")
        if (player.baseConstructionLvl < MIN_CONSTRUCTION) {
            chatNpc(
                neutral,
                "First things first, young one! There is not much point in having a family crest " +
                    "if you cannot display it. You should train construction until you can build " +
                    "a wall decoration in your dining room.",
            )
            return
        }
        if (player.crestId == 0) {
            player.crestId = DEFAULTS[access.random.of(0, DEFAULTS.lastIndex)].ordinal + 1
        }
        chatNpc(
            happy,
            "According to my records, your crest is ${Crest.entries[player.crestId - 1].title}.",
        )
        access.publish(PlayerActivityEvent(player, "crest_found"))
        if (choice2("I don't like that crest. Can I have a different one?", true, "Thanks!", false)) {
            changeCrest()
        } else {
            chatPlayer(happy, "Thanks!")
            chatNpc(happy, "You're welcome.")
        }
    }

    private suspend fun Dialogue.changeCrest() {
        chatPlayer(quiz, "I don't like that crest. Can I have a different one?")
        chatNpc(neutral, "Mmm, very well. Changing your crest will cost 5,000 coins.")
        if (player.inv.count(COINS) < Crest.Asgarnia.price) {
            chatPlayer(neutral, "I'll have to go get some.")
            return
        }
        chatNpc(quiz, "There are many different symbols; which one would you like?")
        val picked =
            access.menu(
                "Which crest would you like?",
                hotkeys = false,
                choices = Crest.entries.map(Crest::title) + "Cancel",
            )
        val crest = Crest.entries.getOrNull(picked) ?: return
        refusal(crest)?.let {
            chatNpc(neutral, it)
            return
        }
        if (crest == Crest.Money && !agreeToMoney()) {
            return
        }
        if (access.invDel(player.inv, COINS, crest.price).failure) {
            chatPlayer(neutral, "But I'll have to go and fetch the money.")
            return
        }
        player.crestId = crest.ordinal + 1
        access.publish(PlayerActivityEvent(player, "crest_changed:${crest.name}"))
        chatNpc(happy, crest.reply)
    }

    private suspend fun Dialogue.agreeToMoney(): Boolean {
        chatNpc(
            quiz,
            "You wish to represent yourself by a moneybag? I think to make that meaningful I " +
                "should increase the price to 500,000 coins. Do you agree?",
        )
        if (choice2("All right.", true, "No way!", false)) {
            chatPlayer(neutral, "All right.")
            return true
        }
        chatPlayer(angry, "No way!")
        chatNpc(
            neutral,
            "Well we can't have just any pauper using a money-bag as a symbol, can we? You'll " +
                "have to choose a different symbol.",
        )
        return false
    }

    private fun Dialogue.refusal(crest: Crest): String? =
        when (crest) {
            Crest.Arrav ->
                ("But that legendary shield is still lost! I don't think it would be proper for " +
                    "you to wear its symbol.")
                    .takeUnless { hasCompleted("quest_shieldofarrav") }
            Crest.Dorgeshuun ->
                ("Hmm, have you ever even met the Dorgeshuun? I don't think you should wear their " +
                    "symbol until you have made contact with that lost tribe.")
                    .takeUnless { hasCompleted("quest_losttribe") }
            Crest.Dragon ->
                ("When the dragon on Crandor Isle remains undefeated? I think you should prove " +
                    "yourself a dragon-slayer before you can wear a dragon symbol!")
                    .takeUnless { hasCompleted("quest_dragonslayer1") }
            Crest.Fairy ->
                ("A fairy? Fairies are rumoured to exist in a lost city somewhere. I don't think I " +
                    "should let you use them as a symbol until you have met them in person.")
                    .takeUnless { hasCompleted("quest_lostcity") }
            Crest.Guthix,
            Crest.Saradomin,
            Crest.Zamorak -> NOT_DEVOUT.takeIf { player.basePrayerLvl < MIN_PRAYER }
            Crest.Horse ->
                ("A horse? I know people talk about them, but I'm not at all sure they ever " +
                    "existed. I don't think I could let you use one as your symbol unless you can " +
                    "fetch me some kind of model of one.")
                    .takeUnless { TOY_HORSES.any { it in player.inv } }
            Crest.Skull ->
                ("A symbol of death? You do not seem like a killer to me; perhaps some other " +
                    "symbol would suit you better.")
                    .takeUnless { player.skullIcon != null }
            else -> null
        }

    private fun Dialogue.hasCompleted(quest: String) = QuestRequirements.hasCompleted(player, quest)

    private companion object {
        const val COINS = "obj.coins"
        const val MIN_CONSTRUCTION = 16
        const val MIN_PRAYER = 70
        const val NOT_DEVOUT =
            "You do not seem to be very devoted to any god. I will not let you have a divine " +
                "symbol unless you have level 70 prayer."
        val DEFAULTS = listOf(Crest.Asgarnia, Crest.Kandarin, Crest.Misthalin, Crest.Varrock)
        val TOY_HORSES =
            setOf("obj.horsey_brown", "obj.horsey_white", "obj.horsey_black", "obj.horsey_grey")
    }
}

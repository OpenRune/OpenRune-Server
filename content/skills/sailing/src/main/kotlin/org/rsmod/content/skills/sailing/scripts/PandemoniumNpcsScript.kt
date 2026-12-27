package org.rsmod.content.skills.sailing.scripts

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerShopBought
import org.rsmod.api.script.onPlayerShopBuyPrepare
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class PandemoniumNpcsScript @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(BRASS_HAND_HARRY) { talkBrassHandHarry(it.npc) }
        onOpNpc1(STEVE_BEANIE) { talkSteveBeanie(it.npc) }
        onPlayerShopBuyPrepare {
            if (shop.inv.type.id in PUB_INV_IDS) {
                depletesStock = false
            }
        }
        onPlayerShopBought {
            if (shop.inv.type.id !in PUB_INV_IDS) return@onPlayerShopBought
            // The stock never changes, so nothing marks the slot: live resends it after each purchase.
            val slot = shop.inv.indexOfFirst { it?.id == item.id }
            if (slot != -1) UpdateInventory.resendSlot(shop.inv, slot)
        }
    }

    private suspend fun ProtectedAccess.talkBrassHandHarry(npc: Npc) {
        startDialogue(npc) {
            chatPlayer(happy, "Hello there!")
            when {
                player.sailingCapePurchased -> harryRepeatCustomer()
                statBase(SAILING) >= MAX_LEVEL -> harryFirst99()
                else -> harryStandard()
            }
        }
    }

    private suspend fun Dialogue.harryStandard() {
        chatNpc(quiz, "Do I know you?")
        chatPlayer(neutral, "I don't think so.")
        chatNpc(neutral, "Then I will have to ask you to move on.")
        chatPlayer(confused, "But...")
        chatNpc(
            neutral,
            "Here's a word of advice: Don't take things personally. I get a lot of wannabes bothering me " +
                "and wanting to join my crew, but I'm not here to offer out cheap thrills.",
        )
        when (choice3("So what are you here for?", 1, "Can you tell me about your cape?", 2, "Fair enough.", 3)) {
            1 -> {
                chatPlayer(quiz, "So what are you here for?")
                chatNpc(neutral, "To enjoy a drink and not be bothered. Now, if you'll excuse me...")
            }
            2 -> {
                chatPlayer(quiz, "Can you tell me about your cape?")
                chatNpc(
                    neutral,
                    "Fine. This cape marks me as someone who has mastered the art of sailing. Only those who " +
                        "are skilled enough and brave enough to face anything the seas throw at them are " +
                        "allowed to wear one.",
                )
                chatPlayer(quiz, "So could I have one?")
                chatNpc(neutral, "No. Now, if you'll excuse me...")
                mesbox(
                    "You need to have fully mastered the Sailing skill by reaching level 99 to be able to buy " +
                        "and wear the Sailing Skillcape.",
                )
            }
            else -> chatPlayer(neutral, "Fair enough.")
        }
    }

    private suspend fun Dialogue.harryFirst99() {
        chatNpc(neutral, "Hmm... I've heard about you.")
        chatPlayer(quiz, "You have?")
        chatNpc(
            neutral,
            "Aye. Apparently you're someone who mostly knows what they're doing when it comes to sailing. " +
                "I find it's a rarity these days.",
        )
        chatPlayer(happy, "Thank you!")
        val cape = choice2("Can you tell me about your cape?", true, "I'd best be off.", false)
        if (!cape) {
            chatPlayer(neutral, "I'd best be off.")
            return
        }
        chatPlayer(quiz, "Can you tell me about your cape?")
        chatNpc(
            neutral,
            "This cape marks me as someone who has mastered the art of sailing. Only those who are skilled " +
                "enough and brave enough to face anything the seas throw at them are allowed to wear one.",
        )
        chatPlayer(quiz, "So could I have one?")
        chatNpc(
            neutral,
            "Aye, you've earned that right. Unlike most of the rabble around here, you've actually put in the " +
                "work to master the seas. However, a cape like this doesn't come for free. It will cost you " +
                "99,000 coins.",
        )
        harryOffers()
    }

    // TODO(content): the wiki's repeat-purchase transcript is incomplete; only the options it lists are offered.
    private suspend fun Dialogue.harryRepeatCustomer() {
        chatNpc(neutral, "Ah, you again. Do you need something?")
        chatPlayer(quiz, "I'd like to talk about your cape again.")
        chatNpc(quiz, "What about it?")
        chatPlayer(quiz, "Could I buy another one?")
        chatNpc(neutral, "Aye, but a cape like this doesn't come for free. It will cost you 99,000 coins.")
        harryOffers()
    }

    private suspend fun Dialogue.harryOffers() {
        val buy =
            choice2(
                "A small price to pay for such a fantastic cape.",
                true,
                "On second thoughts, I've changed my mind.",
                false,
            )
        if (!buy) {
            chatPlayer(neutral, "On second thoughts, I've changed my mind.")
            chatNpc(neutral, "Suit yourself. The offer still stands.")
            return
        }
        harrySells()
    }

    private suspend fun Dialogue.harrySells() {
        chatPlayer(happy, "A small price to pay for such a fantastic cape.")
        if (!player.buySailingCape(trimmed = access.count99s() >= 2)) {
            // UNVERIFIED: no live capture of either failure line.
            if (player.inv.count(COINS) < CAPE_COST) {
                chatNpc(neutral, "Come back when you have the 99,000 coins.")
            } else {
                chatNpc(neutral, "You'll need two free inventory spaces for the cape and its hood.")
            }
            return
        }
        player.sailingCapePurchased = true
        mesbox("You buy a Sailing Skillcape from Brass Hand Harry.")
        chatNpc(neutral, "Treat it well.")
    }

    // TODO(content): Steve's menu changes with Pandemonium's stage: the first meeting and "About Will
    // and Anne..." while it's under way, and "Got any work that needs doing here?" for Prying Times.
    // Neither quest is scripted yet, so only the menu after Pandemonium is offered.
    private suspend fun ProtectedAccess.talkSteveBeanie(npc: Npc) {
        startDialogue(npc) {
            chatNpc(happy, "Yarr! What will it be?")
            while (true) {
                when (
                    choice4(
                        "Let's see what you have.",
                        1,
                        "Any word from Old Grog?",
                        2,
                        "Could you tell me about the Pandemonium's one rule?",
                        3,
                        "Nothing, thanks.",
                        4,
                    )
                ) {
                    1 -> {
                        chatPlayer(happy, "Let's see what you have.")
                        chatNpc(happy, "Aye!")
                        openPub(npc)
                        return@startDialogue
                    }
                    2 -> {
                        chatPlayer(quiz, "Any word from Old Grog?")
                        chatNpc(
                            neutral,
                            "Nothing yet, you scallywag, but keep checking in. I'm sure he'll have something " +
                                "soon. Now, what will it be?",
                        )
                    }
                    3 -> {
                        chatPlayer(quiz, "Could you tell me about the Pandemonium's one rule?")
                        chatNpc(
                            neutral,
                            "Avast! The mainland kingdoms have no authority here. Their laws do not apply. " +
                                "Instead, we just have our one rule that keeps the Pandemonium afloat: Never " +
                                "disrespect your fellow patron.",
                        )
                        chatNpc(
                            neutral,
                            "We don't care who you are. Indeed, pirates and customs officers can enjoy a drink " +
                                "here, side by side. Savvy?",
                        )
                        chatPlayer(
                            quiz,
                            "So anyone is welcome here as long as they don't commit an offense against any of " +
                                "the other patrons?",
                        )
                        chatNpc(happy, "Yarr! You've got it! Now, what will it be?")
                    }
                    else -> {
                        chatPlayer(neutral, "Nothing, thanks.")
                        chatNpc(happy, "Shiver me timbers!")
                        return@startDialogue
                    }
                }
            }
        }
    }

    /** The same stock as Steve's Trade option: whirlpool surprise once it has been claimed from Ralph. */
    private fun ProtectedAccess.openPub(steve: Npc) {
        val inventory = if (player.vars[WHIRLPOOL_UNLOCK] != 0) PUB_INV_UNLOCKED else PUB_INV
        shops.open(player, steve, PUB_NAME, inventory)
    }

    private fun ProtectedAccess.count99s(): Int =
        ALL_STATS.count { statBase(it) >= MAX_LEVEL }

    private companion object {
        private const val BRASS_HAND_HARRY = "npc.brass_hand_harry"
        private const val STEVE_BEANIE = "npc.steve_beanie"
        private const val PUB_NAME = "The Pandemonium"
        private const val PUB_INV = "inv.pub_pandemonium"
        private const val PUB_INV_UNLOCKED = "inv.pub_pandemonium_2"
        private val PUB_INV_IDS = setOf(PUB_INV.asRSCM(RSCMType.INV), PUB_INV_UNLOCKED.asRSCM(RSCMType.INV))
        private const val WHIRLPOOL_UNLOCK = "varbit.sailing_bt_tempor_tantrum_collected_whirlpool_surprise"
        private const val SAILING = "stat.sailing"
        private const val COINS = "obj.coins"
        private const val MAX_LEVEL = 99

        private val ALL_STATS =
            listOf(
                "stat.attack", "stat.defence", "stat.strength", "stat.hitpoints", "stat.ranged",
                "stat.prayer", "stat.magic", "stat.cooking", "stat.woodcutting", "stat.fletching",
                "stat.fishing", "stat.firemaking", "stat.crafting", "stat.smithing", "stat.mining",
                "stat.herblore", "stat.agility", "stat.thieving", "stat.slayer", "stat.farming",
                "stat.runecrafting", "stat.hunter", "stat.construction", "stat.sailing",
            )
    }
}

/** Swaps 99,000 coins for the cape and hood in one go, so the coins' slot can take one of them. */
public fun Player.buySailingCape(trimmed: Boolean): Boolean {
    val cape = if (trimmed) SAILING_CAPE_T_ID else SAILING_CAPE_ID
    val result =
        invTransaction(inv) {
            val pack = select(inv)
            delete {
                from = pack
                obj = COINS_ID
                strictCount = CAPE_COST
            }
            insert {
                into = pack
                obj = cape
                strictCount = 1
            }
            insert {
                into = pack
                obj = SAILING_HOOD_ID
                strictCount = 1
            }
        }
    return result.success
}

internal var Player.sailingCapePurchased by boolVarBit("varbit.skillcape_sailing_purchased")

private val COINS_ID = "obj.coins".asRSCM(RSCMType.OBJ)
private val SAILING_CAPE_ID = "obj.skillcape_sailing".asRSCM(RSCMType.OBJ)
private val SAILING_CAPE_T_ID = "obj.skillcape_sailing_trimmed".asRSCM(RSCMType.OBJ)
private val SAILING_HOOD_ID = "obj.skillcape_sailing_hood".asRSCM(RSCMType.OBJ)
private const val CAPE_COST = 99_000

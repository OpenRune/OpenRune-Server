package org.rsmod.content.skills.sailing.scripts

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class PandemoniumNpcsScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(BRASS_HAND_HARRY) { talkBrassHandHarry(it.npc) }
        onOpNpc1(STEVE_BEANIE) { talkSteveBeanie(it.npc) }
    }

    private suspend fun ProtectedAccess.talkBrassHandHarry(npc: Npc) {
        startDialogue(npc) {
            chatNpc(happy, "Ahoy there, sailor! I'm Brass Hand Harry, master of the Sailing skill.")
            if (statBase(SAILING) < MAX_LEVEL) {
                chatNpc(
                    neutral,
                    "Come back and see me once you've reached level 99 Sailing, and I'll be proud to sell you a Sailing cape of accomplishment!",
                )
                return@startDialogue
            }
            chatNpc(happy, "Blimey — level 99 Sailing! You've conquered every sea from the Bay of Sarim to the far reaches!")
            chatNpc(quiz, "Would you like to buy a Sailing cape and hood for 99,000 coins?")
            val buy = choice2("Yes, I'll buy a Sailing cape (99,000 coins).", true, "No thanks.", false)
            if (!buy) {
                chatPlayer(neutral, "No thanks, maybe later.")
                return@startDialogue
            }
            if (!player.buySailingCape(trimmed = count99s() >= 2)) {
                if (invTotal(inv, COINS) < CAPE_COST) {
                    chatNpc(sad, "You don't have enough coins on you. You'll need 99,000 coins.")
                } else {
                    chatNpc(sad, "You'll need at least two free inventory spaces for the cape and hood.")
                }
                return@startDialogue
            }
            chatNpc(happy, "Wear it with pride, captain! Fair winds and following seas!")
        }
    }

    private suspend fun ProtectedAccess.talkSteveBeanie(npc: Npc) {
        if (!SailingQuests.completed(player, SailingQuests.PANDEMONIUM)) {
            steveFirstMeeting(npc)
            return
        }
        startDialogue(npc) {
            chatNpc(happy, "Yarr! What will it be?")
            while (true) {
                val rule =
                    choice2("Could you tell me about the Pandemonium's one rule?", true, "Nothing, thanks.", false)
                if (!rule) {
                    chatPlayer(neutral, "Nothing, thanks.")
                    chatNpc(happy, "Shiver me timbers!")
                    return@startDialogue
                }
                chatPlayer(quiz, "Could you tell me about the Pandemonium's one rule?")
                chatNpc(
                    neutral,
                    "Avast! The mainland kingdoms have no authority here. Their laws do not apply. Instead, we " +
                        "just have our one rule that keeps the Pandemonium afloat: Never disrespect your fellow patron.",
                )
                chatNpc(
                    neutral,
                    "We don't care who you are. Indeed, pirates and customs officers can enjoy a drink here, " +
                        "side by side. Savvy?",
                )
                chatPlayer(
                    quiz,
                    "So anyone is welcome here as long as they don't commit an offense against any of the " +
                        "other patrons?",
                )
                chatNpc(happy, "Yarr! You've got it! Now, what will it be?")
            }
        }
    }

    private suspend fun ProtectedAccess.steveFirstMeeting(npc: Npc) {
        startDialogue(npc) {
            chatNpc(
                happy,
                "Yo ho ho and a Jolly Roger to you, me hearty! I can see from the fact that you're totally " +
                    "drenched from head to toe that you are a fellow scallywag sailor! The name's Steve Beanie! " +
                    "Pleased to meet you.",
            )
            chatPlayer(confused, "I think I must be having some sort of fever dream... or maybe I'm dead?")
            chatNpc(
                laugh,
                "Ha! Far from it, matey! Though the fever dream I can't comment on. They're rather common around " +
                    "here... but I assure you that it's well-nigh certainly like enough most likely not the rum " +
                    "doing it!",
            )
            chatPlayer(confused, "Okay... You said words there, but I don't think they actually formed a sentence.")
            chatNpc(
                happy,
                "Ah, me wee hearty! You seem to be having quite the crisis! Thankfully, you've rigged the " +
                    "starboard and docked yourself at the right port! Welcome to the Pandemonium!",
            )
            chatPlayer(quiz, "Pandemonium?")
            chatNpc(
                happy,
                "Aye! To be sure! This here is the finest establishment in all the seas. Sit back! Have a drink! " +
                    "Let the good times, and the rum, flow!",
            )
        }
    }

    private fun ProtectedAccess.count99s(): Int =
        ALL_STATS.count { statBase(it) >= MAX_LEVEL }

    private companion object {
        private const val BRASS_HAND_HARRY = "npc.brass_hand_harry"
        private const val STEVE_BEANIE = "npc.steve_beanie"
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
internal fun Player.buySailingCape(trimmed: Boolean): Boolean {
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

private val COINS_ID = "obj.coins".asRSCM(RSCMType.OBJ)
private val SAILING_CAPE_ID = "obj.skillcape_sailing".asRSCM(RSCMType.OBJ)
private val SAILING_CAPE_T_ID = "obj.skillcape_sailing_trimmed".asRSCM(RSCMType.OBJ)
private val SAILING_HOOD_ID = "obj.skillcape_sailing_hood".asRSCM(RSCMType.OBJ)
private const val CAPE_COST = 99_000

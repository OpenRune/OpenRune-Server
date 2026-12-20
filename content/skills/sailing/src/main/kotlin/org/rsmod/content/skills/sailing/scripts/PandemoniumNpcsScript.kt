package org.rsmod.content.skills.sailing.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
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
            if (invTotal(inv, COINS) < CAPE_COST) {
                chatNpc(sad, "You don't have enough coins on you. You'll need 99,000 coins.")
                return@startDialogue
            }
            if (inv.freeSpace() < 2) {
                chatNpc(sad, "You'll need at least two free inventory spaces for the cape and hood.")
                return@startDialogue
            }
            invDel(inv, COINS, CAPE_COST)
            val trimmed = count99s() >= 2
            val cape = if (trimmed) SAILING_CAPE_T else SAILING_CAPE
            invAdd(inv, cape, 1)
            invAdd(inv, SAILING_HOOD, 1)
            chatNpc(happy, "Wear it with pride, captain! Fair winds and following seas!")
        }
    }

    private suspend fun ProtectedAccess.talkSteveBeanie(npc: Npc) {
        startDialogue(npc) {
            chatNpc(happy, "Welcome to The Pandemonium, captain! The finest pirate hub on the open sea.")
            chatNpc(
                neutral,
                "Check the notice board for port tasks, speak to Junior Jim down at the docks for your vessels, " +
                    "or have a word with Chartin' Charles if you're charting the seas.",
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
        private const val SAILING_CAPE = "obj.skillcape_sailing"
        private const val SAILING_CAPE_T = "obj.skillcape_sailing_trimmed"
        private const val SAILING_HOOD = "obj.skillcape_sailing_hood"
        private const val MAX_LEVEL = 99
        private const val CAPE_COST = 99_000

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

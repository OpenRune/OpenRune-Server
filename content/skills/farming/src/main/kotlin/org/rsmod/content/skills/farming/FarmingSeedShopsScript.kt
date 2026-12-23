package org.rsmod.content.skills.farming

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FarmingSeedShopsScript @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.hosidius_farmingstore") { startDialogue(it.npc) { vannah(it.npc) } }
        onOpNpc3("npc.hosidius_farmingstore") { openVannahShop(player, it.npc) }
        onOpNpc1("npc.fortis_shop_farming") { startDialogue(it.npc) { agelus(it.npc) } }
        onOpNpc3("npc.fortis_shop_farming") { openAgelusShop(player, it.npc) }
    }

    private suspend fun Dialogue.agelus(npc: Npc) {
        chatNpc(
            neutral,
            "Nilsal, iknami. Welcome to my farm. Are you in need of some farming supplies?",
        )
        if (choice2("Yes please.", true, "No thank you.", false)) {
            chatPlayer(neutral, "Yes please.")
            openAgelusShop(player, npc)
        } else {
            chatPlayer(neutral, "No thank you.")
            chatNpc(neutral, "As you wish.")
        }
    }

    private suspend fun Dialogue.vannah(npc: Npc) {
        chatNpc(quiz, "Need some farming supplies?")
        when (choice3("What is this place?", 1, "What have you got?", 2, "No, I'm fine.", 3)) {
            1 -> {
                chatPlayer(quiz, "What is this place?")
                chatNpc(
                    neutral,
                    "It's a farming supply stall. Hosidius is farming country, so it's a big business. " +
                        "Do you need anything now?",
                )
                if (choice2("What have you got?", true, "No, I'm fine.", false)) {
                    chatPlayer(quiz, "What have you got?")
                    openVannahShop(player, npc)
                } else {
                    chatPlayer(neutral, "No, I'm fine.")
                }
            }
            2 -> {
                chatPlayer(quiz, "What have you got?")
                openVannahShop(player, npc)
            }
            else -> chatPlayer(neutral, "No, I'm fine.")
        }
    }

    private fun openVannahShop(player: Player, npc: Npc) {
        shops.open(player, npc, "Vannah's Farming Stall", "inv.skill_guide_farming_special")
    }

    private fun openAgelusShop(player: Player, npc: Npc) {
        shops.open(player, npc, "Agelus' Farm Shop", "inv.fortis_shop_farming")
    }
}

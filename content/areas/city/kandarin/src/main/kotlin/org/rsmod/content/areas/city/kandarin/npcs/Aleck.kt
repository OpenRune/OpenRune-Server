package org.rsmod.content.areas.city.kandarin.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Aleck @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(ALECK) { startDialogue(it.npc) { aleck(it.npc) } }
        onOpNpc5(ALECK) { openShop(it.npc) }
    }

    private fun ProtectedAccess.openShop(npc: Npc) {
        shops.open(player, npc, "Aleck's Hunter Emporium.", "inv.hunting_shop_yanille")
    }

    private suspend fun Dialogue.aleck(npc: Npc) {
        chatPlayer(happy, "Hello.")
        chatNpc(
            happy,
            "Hello, hello, and a most warm welcome to my Hunter Emporium. We have everything the " +
                "discerning Hunter could need.",
        )
        chatNpc(
            quiz,
            "Would you like me to show you our range of equipment? Or was there something " +
                "specific you were after?",
        )
        when (
            choice3(
                "Ok, let's see what you've got!",
                1,
                "I'm not interested, thanks.",
                2,
                "Who's that guy over there?",
                3,
            )
        ) {
            1 -> {
                chatPlayer(happy, "Ok, let's see what you've got!")
                access.openShop(npc)
            }
            2 -> {
                chatPlayer(neutral, "I'm not interested, thanks.")
                chatNpc(
                    neutral,
                    "Well, if you do ever find yourself in need of the finest Hunter equipment " +
                        "available, then you know where to come.",
                )
            }
            3 -> {
                chatPlayer(quiz, "Who's that guy over there?")
                chatNpc(
                    neutral,
                    "Him? I think he might be crazy. Either that or he's seeking attention.",
                )
                chatNpc(
                    neutral,
                    "He keeps trying to sell me these barmy looking weapons he's invented. I " +
                        "can't see them working, personally.",
                )
            }
        }
    }

    private companion object {
        const val ALECK = "npc.hunting_shop_owner_yanille"
    }
}

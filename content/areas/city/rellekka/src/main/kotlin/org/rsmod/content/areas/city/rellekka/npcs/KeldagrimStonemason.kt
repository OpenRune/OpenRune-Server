package org.rsmod.content.areas.city.rellekka.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class KeldagrimStonemason @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(STONEMASON) { startDialogue(it.npc) { stonemason(it.npc) } }
        onOpNpc3(STONEMASON) { openShop(it.npc) }
    }

    private fun ProtectedAccess.openShop(npc: Npc) {
        shops.open(player, npc, "Keldagrim Stonemason", "inv.poh_stonemason_shop")
    }

    private suspend fun Dialogue.stonemason(npc: Npc) {
        chatNpc(quiz, "Do you want to buy any stone for building? Or gold leaf?")
        when (choice3("Yes please", 1, "No thanks", 2, "What kind of stone do you sell?", 3)) {
            1 -> access.openShop(npc)
            2 -> chatPlayer(neutral, "No thanks.")
            3 -> {
                chatPlayer(quiz, "What kind of stone do you sell?")
                chatNpc(
                    happy,
                    "A few kinds. Limestone, of course. Here in Keldagrim we're surrounded by " +
                        "the stuff so I can practically give it away!",
                )
                chatNpc(
                    happy,
                    "Marble is much better, of course, but it costs a lot for me to get hold of " +
                        "it. I also sell gold leaf, which can be used to decorate furniture made " +
                        "of marble or mahogany.",
                )
                chatNpc(
                    happy,
                    "Then for the very special furniture I sell these magic stones. Only the " +
                        "most skilled builders can work them.",
                )
                chatNpc(quiz, "So, do you want to buy anything?")
                if (choice2("Yes please", true, "No thanks", false)) {
                    access.openShop(npc)
                }
            }
        }
    }

    private companion object {
        const val STONEMASON = "npc.poh_stonemason"
    }
}

package org.rsmod.content.areas.city.varrock.npcs.shops

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Zaff's shop. The diary's daily battlestaves come from his barrel, in the diary module. */
class StaffShop @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(ZAFF) { startDialogue(it.npc) { zaff(it.npc) } }
        onOpNpc3(ZAFF) { player.openStaffShop(it.npc) }
    }

    private fun Player.openStaffShop(npc: Npc) {
        shops.open(this, npc, "Zaff's Superior Staffs!", "inv.memberstaffshop")
    }

    private suspend fun Dialogue.zaff(npc: Npc) {
        chatNpc(
            quiz,
            "Would you like to buy or sell some staffs? Or is there something else you need?",
        )
        val extraStock = "Have you any extra stock of battlestaffs I can buy?"
        val options =
            listOfNotNull(
                "Yes, please!" to Topic.Shop,
                (extraStock to Topic.Battlestaves).takeIf {
                    player.vars["varbit.varrock_easy_reward"] != 0
                },
                "No, thank you." to Topic.Leave,
            )
        when (menu(*options.toTypedArray())) {
            Topic.Shop -> player.openStaffShop(npc)
            Topic.Battlestaves -> {
                chatPlayer(quiz, extraStock)
                chatNpc(happy, "For you, my friend, maybe. Take a look in the barrel in the corner.")
            }
            Topic.Leave -> {
                chatPlayer(neutral, "No, thank you.")
                chatNpc(happy, "Well, 'stick' your head in again if you change your mind.")
                chatPlayer(happy, "Huh, terrible pun! You just can't get the 'staff' these days!")
            }
        }
    }

    private enum class Topic {
        Shop,
        Battlestaves,
        Leave,
    }

    private companion object {
        const val ZAFF = "npc.zaff"
    }
}

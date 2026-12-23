package org.rsmod.content.areas.zeah.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WarrensShopkeeper @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(SHOPKEEPER) { startDialogue(it.npc) { shopkeeper(it.npc) } }
        onOpNpc3(SHOPKEEPER) { player.openShop(it.npc) }
    }

    private suspend fun Dialogue.shopkeeper(npc: Npc) {
        chatNpc(happy, "Can I help you at all?")
        if (choice2("Yes please. What are you selling?", true, "No thanks.", false)) {
            player.openShop(npc)
        } else {
            chatPlayer(neutral, "No thanks.")
        }
    }

    private fun Player.openShop(npc: Npc) =
        shops.open(this, npc, "Warrens General Store", "inv.lletyageneralshop1")

    private companion object {
        const val SHOPKEEPER = "npc.warrens_shopkeeper"
    }
}

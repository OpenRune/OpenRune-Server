package org.rsmod.content.areas.city.kandarin.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CandleMaker @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(CANDLE_MAKER) { startDialogue(it.npc) { candleMaker(it.npc) } }
        onOpNpc3(CANDLE_MAKER) { shops.open(player, it.npc, SHOP_NAME, SHOP) }
    }

    private suspend fun Dialogue.candleMaker(npc: Npc) {
        chatNpc(happy, "Hi! Would you be interested in some of my fine candles?")
        if (!choice2("Yes please.", true, "No thank you.", false)) {
            chatPlayer(neutral, "No thank you.")
            return
        }
        chatPlayer(happy, "Yes please.")
        shops.open(player, npc, SHOP_NAME, SHOP)
    }

    private companion object {
        const val CANDLE_MAKER = "npc.candle_maker"
        const val SHOP_NAME = "Candle Shop"
        const val SHOP = "inv.candleshop"
    }
}

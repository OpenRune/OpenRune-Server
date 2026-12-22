package org.rsmod.content.areas.city.desert.npcs

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BlackjackSeller : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(SELLER) { startDialogue(it.npc) { offer() } }
        onOpNpc3(SELLER) { startDialogue(it.npc) { offer() } }
    }

    private suspend fun Dialogue.offer() {
        chatNpc(happy, "Blackjacks! Get your blackjacks here! Only $PRICE coins for a willow one.")
        if (!choice2("Yes please.", true, "No thanks.", false)) {
            chatPlayer(neutral, "No thanks.")
            return
        }
        chatPlayer(happy, "Yes please.")
        when (sell(player)) {
            Sale.Sold -> objbox(BLACKJACK, "You buy a willow blackjack.")
            Sale.NoCoins -> chatNpc(neutral, "Come back when you have $PRICE coins.")
            Sale.NoSpace -> chatNpc(neutral, "You don't have room to carry it.")
        }
    }

    internal enum class Sale {
        Sold,
        NoCoins,
        NoSpace,
    }

    internal companion object {
        const val SELLER = "npc.feud_bjseller"
        const val BLACKJACK = "obj.blackjack_willow"
        const val PRICE = 600

        fun sell(player: Player): Sale {
            if (player.inv.count("obj.coins") < PRICE) return Sale.NoCoins
            val sold = player.invExchange(mapOf("obj.coins" to PRICE), BLACKJACK)
            return if (sold) Sale.Sold else Sale.NoSpace
        }
    }
}

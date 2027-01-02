package org.rsmod.content.areas.city.varrock.npcs

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import jakarta.inject.Inject
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.output.objExamine
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfModalButton
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

/** The market price lists shown by the Grand Exchange's pricing experts. */
class PriceGuide @Inject constructor(private val marketPrices: MarketPrices) {
    /** Lists the stock of the [goods] inventory, each item with its guide price as the amount. */
    fun ProtectedAccess.openPriceGuide(goods: String, title: String) {
        val list = Inventory(goods)
        list.type.stock.forEachIndexed { slot, stock ->
            val type = ServerCacheManager.getItem(stock.obj) ?: error("No obj ${stock.obj}")
            list.set(slot, InvObj(type, marketPrices[type] ?: type.cost))
        }
        UpdateInventory.updateInvFull(player, list)
        ifOpenMainModal("interface.ge_pricelist")
        player.runClientScript(PRICE_LIST_SCRIPT, list.type.id, title)
        ifSetEvents("component.ge_pricelist:list", 0 until list.occupiedSpace(), IfEvent.Op10)
    }

    private companion object {
        const val PRICE_LIST_SCRIPT = 799
    }
}

class PriceGuideScript @Inject constructor(private val marketPrices: MarketPrices) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfModalButton("component.ge_pricelist:list") {
            it.obj?.let { type -> player.objExamine(type, 1, marketPrices[type] ?: type.cost) }
        }
    }
}

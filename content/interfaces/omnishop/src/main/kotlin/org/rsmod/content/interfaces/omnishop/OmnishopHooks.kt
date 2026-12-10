package org.rsmod.content.interfaces.omnishop

import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule

interface OmnishopBuyHook {
    fun denial(player: Player, stockRow: Int): String? = null

    fun replacesObj(stockRow: Int): Boolean = false

    fun purchased(player: Player, shopRow: Int, stockRow: Int, obj: Int, quantity: Int) {}
}

class OmnishopModule : PluginModule() {
    override fun bind() {
        newSetBinding<OmnishopBuyHook>()
    }
}

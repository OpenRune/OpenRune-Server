package org.rsmod.content.generic.npcs.shopkeeper

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onApContentNpc3
import org.rsmod.api.script.onApContentNpc5
import org.rsmod.api.script.onOpContentNpc3
import org.rsmod.api.script.onOpContentNpc4
import org.rsmod.api.script.onOpContentNpc5
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ShopkeeperScript
@Inject
constructor(private val shops: Shops, private val interactions: NpcInteractions) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpContentNpc3("content.shopkeeper") { trade(it.npc, op = 3) }
        onOpContentNpc4("content.shopkeeper") { trade(it.npc, op = 4) }
        onOpContentNpc5("content.shopkeeper") { trade(it.npc, op = 5) }
        onOpNpc5("npc.duel_fadli") { trade(it.npc, op = 5) }
        onApContentNpc3("content.shopkeeper") { tradeAcrossCounter(it.npc, op = 3) }
        onApContentNpc5("content.shopkeeper") { tradeAcrossCounter(it.npc, op = 5) }
    }

    private fun ProtectedAccess.trade(npc: Npc, op: Int) {
        val type = interactions.multiNpc(npc.visType, player.vars) ?: npc.visType
        if (type.actions.getOpOrNull(op - 1) !in TRADE_OPTIONS) {
            mes(constants.dm_default)
            return
        }
        shops.open(player, npc, type = type)
    }

    /** Serves a player two tiles away only when something blocks the walk up to the npc. */
    private fun ProtectedAccess.tradeAcrossCounter(npc: Npc, op: Int) {
        if (!isWithinApRange(npc, COUNTER_RANGE)) {
            return
        }
        if (lineOfWalk(player.coords, npc.coords)) {
            apRange(COUNTER_RANGE)
            return
        }
        trade(npc, op)
    }

    private companion object {
        const val COUNTER_RANGE = 2
        val TRADE_OPTIONS = setOf("Trade", "Shop", "Buy")
    }
}

package org.rsmod.api.net.rsprot.handlers

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.objs.ExamineObjV2
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.output.objExamine
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class ExamineObjHandler
@Inject
constructor(private val objRegistry: ObjRegistry, private val marketPrices: MarketPrices) :
    MessageHandler<ExamineObjV2> {
    override fun handle(player: Player, message: ExamineObjV2) {
        val coords = CoordGrid(message.x, message.z, player.level)
        val type = ServerCacheManager.getItem(message.id) ?: return
        val stack = objRegistry.findAll(coords)
        val obj = stack.firstOrNull { it.type == type.id && it.isVisibleTo(player) } ?: return
        val marketPrice = marketPrices[type] ?: 0
        player.objExamine(type, obj.count, marketPrice)
    }
}

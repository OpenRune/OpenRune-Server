package org.rsmod.api.net.rsprot.handlers

import dev.openrune.ServerCacheManager
import net.rsprot.protocol.game.incoming.npcs.ExamineNpc
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.game.entity.Player

class ExamineNpcHandler : MessageHandler<ExamineNpc> {
    override fun handle(player: Player, message: ExamineNpc) {
        val type = ServerCacheManager.getNpc(message.id) ?: return
        player.mes(type.examine, ChatType.NpcExamine)
    }
}

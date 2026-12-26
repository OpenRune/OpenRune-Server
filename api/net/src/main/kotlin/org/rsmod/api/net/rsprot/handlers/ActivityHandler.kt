package org.rsmod.api.net.rsprot.handlers

import net.rsprot.protocol.message.IncomingGameMessage
import org.rsmod.game.entity.Player

class ActivityHandler<T : IncomingGameMessage> : MessageHandler<T> {
    override fun handle(player: Player, message: T) {}
}

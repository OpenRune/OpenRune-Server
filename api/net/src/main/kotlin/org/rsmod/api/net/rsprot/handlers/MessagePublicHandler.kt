package org.rsmod.api.net.rsprot.handlers

import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.messaging.MessagePublic
import org.rsmod.api.analytics.ChatCapturedEvent
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PublicMessage

class MessagePublicHandler
@Inject
constructor(private val eventBus: EventBus) : MessageHandler<MessagePublic> {
    override fun handle(player: Player, message: MessagePublic) {
        /*
         * TODO(social): Ignore list currently blocks ignored public chat from the
         *  chatbox through the client ignore list, but overhead public-chat bubbles are
         *  still sent by the player-info public-message mask. For stricter ignore
         *  behavior, possibly filter PublicMessage masks per receiver before sending player info.
         *
         * TODO(trade):
         *  - When trade is implemented, trade requests should be blocked when
         *  either side has the other ignored.
         */

        val publicMessage =
            PublicMessage(
                text = message.message,
                colour = message.colour,
                effect = message.effect,
                clanType = if (message.clanType == -1) null else message.clanType,
                modIcon = player.modLevel.clientCode,
                autoTyper = false,
                pattern = message.pattern?.asByteArray(),
            )
        player.publicMessage = publicMessage
        eventBus.publish(ChatCapturedEvent(player, "public", message.message))
    }
}

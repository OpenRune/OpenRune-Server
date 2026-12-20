package org.rsmod.api.net.rsprot.handlers

import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.misc.user.SetHeading
import org.rsmod.api.player.events.WorldEntityEvents
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player

class SetHeadingHandler @Inject constructor(private val eventBus: EventBus) :
    MessageHandler<SetHeading> {
    override fun handle(player: Player, message: SetHeading) {
        if (player.worldEntity == null || message.heading !in 0..MAX_HEADING) {
            return
        }
        eventBus.publish(WorldEntityEvents.SetHeading(player, message.heading))
    }

    private companion object {
        private const val MAX_HEADING = 15
    }
}

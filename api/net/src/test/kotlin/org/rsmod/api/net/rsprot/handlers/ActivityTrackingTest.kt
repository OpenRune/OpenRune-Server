package org.rsmod.api.net.rsprot.handlers

import io.mockk.mockk
import net.rsprot.protocol.game.incoming.misc.client.Idle
import net.rsprot.protocol.game.incoming.misc.client.MapBuildComplete
import net.rsprot.protocol.message.IncomingGameMessage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.entity.Player

class ActivityTrackingTest {
    @Test
    fun `client messages update last activity cycle`() {
        val player = Player().apply {
            currentMapClock = 123
            lastActivityCycle = 1
        }
        val handler = MessageHandler<IncomingGameMessage> { _, _ -> }
        handler.consume(player, mockk(relaxed = true))
        assertEquals(123, player.lastActivityCycle)
    }

    @Test
    fun `idle and map build complete do not count as activity`() {
        val player = Player().apply {
            currentMapClock = 123
            lastActivityCycle = 1
        }
        val handler = MessageHandler<IncomingGameMessage> { _, _ -> }
        handler.consume(player, mockk<Idle>(relaxed = true))
        assertEquals(1, player.lastActivityCycle)
        handler.consume(player, mockk<MapBuildComplete>(relaxed = true))
        assertEquals(1, player.lastActivityCycle)
    }
}

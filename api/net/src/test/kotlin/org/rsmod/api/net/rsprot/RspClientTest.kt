package org.rsmod.api.net.rsprot

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.embedded.EmbeddedChannel
import java.util.concurrent.TimeUnit.MILLISECONDS
import net.rsprot.protocol.api.Session
import net.rsprot.protocol.game.outgoing.logout.LogoutWithReason
import net.rsprot.protocol.message.IncomingGameMessage
import net.rsprot.protocol.message.OutgoingGameMessage
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.game.process.player.PlayerPostTickProcess
import org.rsmod.api.utils.logging.GameExceptionHandler
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.ShuffledPlayerList

class RspClientTest {
    private val channel = EmbeddedChannel(ChannelInboundHandlerAdapter()).apply { freezeTime() }
    private val session = mockk<Session<Player>>(relaxed = true) {
        every { ctx } returns channel.pipeline().firstContext()
    }
    private val client = RspClient(session, mockk())

    @AfterEach
    fun releaseChannel() {
        channel.finishAndReleaseAll()
    }

    @Test
    fun `a lingering channel closes and clears its queues at the deadline`() {
        client.close()

        channel.advanceTimeBy(1_999, MILLISECONDS)
        channel.runPendingTasks()
        assertTrue(channel.isActive)

        channel.advanceTimeBy(1, MILLISECONDS)
        channel.runPendingTasks()
        assertFalse(channel.isActive)
        verify(exactly = 1) { session.clear() }
    }

    @Test
    fun `an early peer close clears packet queues and cancels the fallback`() {
        client.close()
        channel.runPendingTasks()
        channel.pipeline().close()
        channel.runPendingTasks()

        verify(exactly = 1) { session.clear() }
        assertEquals(-1L, channel.runScheduledPendingTasks())
    }

    @Test
    fun `logout racing peer close drains the final decoded packets`() {
        val finalPacket = mockk<IncomingGameMessage>()
        channel.pipeline().addLast(object : ChannelInboundHandlerAdapter() {
            override fun channelInactive(ctx: ChannelHandlerContext) {
                session.addIncomingMessage(finalPacket)
                ctx.fireChannelInactive()
            }
        })

        channel.eventLoop().execute { channel.pipeline().close() }
        client.close()
        channel.runPendingTasks()

        verifyOrder {
            session.addIncomingMessage(finalPacket)
            session.clear()
        }
    }

    @Test
    fun `requesting close after the channel goes inactive clears packet queues`() {
        channel.close()
        client.close()
        channel.runPendingTasks()
        verify(exactly = 1) { session.clear() }
    }

    @Test
    @Suppress("UNCHECKED_CAST")
    fun `the logout tick flushes the logout packet before the socket closes`() {
        val player = Player().apply {
            client = this@RspClientTest.client as Client<Any, Any>
            loggingOut = true
            closeClient = true
        }
        val players = PlayerList().apply { this[1] = player }
        val postTick = PlayerPostTickProcess(
            eventBus = mockk(relaxed = true),
            playerList = ShuffledPlayerList(players),
            zoneUpdates = mockk(relaxed = true),
            buildAreas = mockk(relaxed = true),
            regions = mockk(relaxed = true),
            facing = mockk(relaxed = true),
            mapUpdates = mockk(relaxed = true),
            runUpdates = mockk(relaxed = true),
            invUpdates = mockk(relaxed = true),
            statUpdates = mockk(relaxed = true),
            exceptionHandler = GameExceptionHandler { error, _ -> throw error },
            playerAutosave = mockk(relaxed = true),
            postTickHooks = emptySet(),
        )

        postTick.process()

        assertTrue(channel.isActive)
        verifyOrder {
            session.queue(match<LogoutWithReason> { it.reason == 0 })
            session.discardLowPriorityCategoryPackets()
            session.flush()
        }
    }

    @Test
    fun `the game stops processing packets after requesting close`() {
        val player = mockk<Player>()
        val finalPacket = mockk<OutgoingGameMessage>()
        val latePacket = mockk<OutgoingGameMessage>(relaxed = true)
        client.read(player)
        client.write(finalPacket)
        client.flushHighPriority()
        client.close()

        client.read(player)
        client.write(latePacket)
        client.flush()
        client.flushHighPriority()

        verify(exactly = 1) { session.processIncomingPackets(player) }
        verify(exactly = 1) { session.queue(finalPacket) }
        verify(exactly = 0) { session.queue(latePacket) }
        verify(exactly = 1) { latePacket.safeRelease() }
        verify(exactly = 1) { session.discardLowPriorityCategoryPackets() }
        verify(exactly = 1) { session.flush() }
    }
}

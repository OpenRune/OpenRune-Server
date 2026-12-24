package org.rsmod.api.net.rsprot

import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import java.util.concurrent.TimeUnit
import net.rsprot.protocol.api.NetworkService
import net.rsprot.protocol.api.Session
import net.rsprot.protocol.game.outgoing.info.Infos
import net.rsprot.protocol.message.OutgoingGameMessage
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player

@ExperimentalUnsignedTypes
private typealias Service = NetworkService<Player>

@OptIn(ExperimentalUnsignedTypes::class)
class RspClient(private val session: Session<Player>, private val infos: Infos) :
    Client<NetworkService<Player>, OutgoingGameMessage> {
    private val lingeringClose =
        LingeringClose(
            delayMillis = CLOSE_DELAY_MILLIS,
            schedule = ::scheduleClose,
            close = { session.ctx.channel().close() },
        )

    override fun close() {
        lingeringClose.request()
    }

    private fun scheduleClose(task: Runnable, delayMillis: Long) {
        val channel = session.ctx.channel()
        val eventLoop = channel.eventLoop()
        val fallback =
            if (channel.isActive) {
                eventLoop.schedule(
                    Runnable { if (channel.isActive) task.run() },
                    delayMillis,
                    TimeUnit.MILLISECONDS,
                )
            } else {
                null
            }
        eventLoop.execute {
            if (!channel.isRegistered) {
                fallback?.cancel(false)
                session.clear()
                return@execute
            }

            // Drain after the decoder delivers its last packets on channelInactive.
            channel.pipeline().addLast(object : ChannelInboundHandlerAdapter() {
                override fun channelInactive(ctx: ChannelHandlerContext) {
                    fallback?.cancel(false)
                    session.clear()
                    ctx.fireChannelInactive()
                }
            })
        }
    }

    override fun write(message: OutgoingGameMessage) {
        if (lingeringClose.requested) {
            message.safeRelease()
            return
        }
        session.queue(message)
    }

    override fun read(player: Player) {
        if (lingeringClose.requested) {
            return
        }
        session.processIncomingPackets(player)
    }

    override fun flush() {
        if (lingeringClose.requested) {
            return
        }
        session.flush()
    }

    override fun flushHighPriority() {
        if (lingeringClose.requested) {
            return
        }
        session.discardLowPriorityCategoryPackets()
        session.flush()
    }

    override fun unregister(service: NetworkService<Player>, player: Player) {
        service.infoProtocols.dealloc(infos)
    }

    private companion object {
        private const val CLOSE_DELAY_MILLIS = 2_000L
    }
}

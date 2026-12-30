package org.rsmod.api.net.rsprot.websocket

import com.github.michaelbull.logging.InlineLogger
import io.netty.bootstrap.Bootstrap
import io.netty.buffer.ByteBuf
import io.netty.channel.Channel
import io.netty.channel.ChannelFuture
import io.netty.channel.ChannelFutureListener
import io.netty.channel.ChannelHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelInitializer
import io.netty.channel.ChannelOption
import io.netty.channel.SimpleChannelInboundHandler
import io.netty.channel.WriteBufferWaterMark
import io.netty.channel.socket.SocketChannel
import io.netty.channel.socket.nio.NioSocketChannel
import io.netty.handler.codec.haproxy.HAProxyMessageEncoder
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler
import io.netty.util.ReferenceCountUtil
import io.netty.util.ReferenceCounted
import java.net.InetSocketAddress

private const val LOOPBACK_HOST = "127.0.0.1"
private const val CONNECT_TIMEOUT_MS = 5_000
private const val MAX_PENDING_BYTES = 256 * 1024
private const val WRITE_WATERMARK_LOW = 32 * 1024
private const val WRITE_WATERMARK_HIGH = 64 * 1024

internal fun interface GameChannelConnector {
    fun connect(browser: Channel, gameHandler: ChannelHandler): ChannelFuture
}

internal class LoopbackGameConnector(
    private val gamePort: Int,
    private val proxyProtocol: Boolean,
) : GameChannelConnector {
    override fun connect(browser: Channel, gameHandler: ChannelHandler): ChannelFuture =
        Bootstrap()
            .group(browser.eventLoop())
            .channel(NioSocketChannel::class.java)
            // The relayed stream is a latency-sensitive game protocol made of small writes;
            // Nagle would sit on them waiting for company and add up to 40ms per packet.
            .option(ChannelOption.TCP_NODELAY, true)
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
            .option(
                ChannelOption.WRITE_BUFFER_WATER_MARK,
                WriteBufferWaterMark(WRITE_WATERMARK_LOW, WRITE_WATERMARK_HIGH),
            )
            .handler(
                object : ChannelInitializer<SocketChannel>() {
                    override fun initChannel(ch: SocketChannel) {
                        if (proxyProtocol) {
                            ch.pipeline().addLast(HAProxyMessageEncoder.INSTANCE)
                        }
                        ch.pipeline().addLast(gameHandler)
                    }
                },
            )
            .connect(LOOPBACK_HOST, gamePort)
}

/**
 * Bridges one browser WebSocket connection to its own loopback TCP connection against the real game
 * port, pumping raw bytes both ways.
 *
 * Two things here are load-bearing rather than incidental. The loopback connect is asynchronous but
 * the browser sends its first game packet the instant the upgrade completes, so frames arriving
 * before the connect lands are queued and drained rather than dropped. And the outbound connection
 * is bound to the browser channel's own event loop, which makes both halves of a relay single
 * threaded: the queue, the counters and the auto-read toggling below need no synchronisation.
 */
internal class WebSocketRelayHandler(
    private val connector: GameChannelConnector,
    private val proxyProtocol: Boolean,
    private val bridgePort: Int,
) : SimpleChannelInboundHandler<WebSocketFrame>() {
    private val logger = InlineLogger()
    private val pending = ArrayDeque<ByteBuf>()
    private var pendingBytes = 0
    private var gameChannel: Channel? = null

    override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
        if (evt is WebSocketServerProtocolHandler.HandshakeComplete) {
            connectToGamePort(ctx)
        }
        super.userEventTriggered(ctx, evt)
    }

    private fun connectToGamePort(ctx: ChannelHandlerContext) {
        val browserChannel = ctx.channel()
        val client = browserChannel.attr(CLIENT_ADDRESS_KEY).get()
        connector
            .connect(browserChannel, GameSocketRelayHandler(browserChannel, client))
            .addListener(
                ChannelFutureListener { future ->
                    if (!future.isSuccess) {
                        logger.warn(future.cause()) {
                            "WebSocket bridge could not reach the loopback game port."
                        }
                        releasePending()
                        browserChannel.close()
                        return@ChannelFutureListener
                    }
                    val game = future.channel()
                    if (!browserChannel.isActive) {
                        releasePending()
                        game.close()
                        return@ChannelFutureListener
                    }
                    gameChannel = game
                    sendProxyHeader(game, browserChannel, client)
                    drainPending(browserChannel, game)
                },
            )
    }

    private fun sendProxyHeader(game: Channel, browserChannel: Channel, client: ClientAddress?) {
        if (!proxyProtocol || client == null) {
            return
        }
        val destination =
            (browserChannel.localAddress() as? InetSocketAddress)?.let { local ->
                local.address?.hostAddress?.let {
                    ClientAddress(it.substringBefore('%'), local.port)
                }
            }
        val header = proxyProtocolHeader(client, destination, bridgePort) ?: return
        game.write(header)
    }

    override fun channelRead0(ctx: ChannelHandlerContext, msg: WebSocketFrame) {
        // Close/ping/pong are handled by WebSocketServerProtocolHandler, and text frames carry no
        // game-protocol meaning, so binary is the only thing worth relaying.
        if (msg !is BinaryWebSocketFrame) {
            return
        }
        val game = gameChannel
        if (game == null) {
            enqueue(ctx, msg.content())
            return
        }
        game.write(msg.content().retain())
    }

    override fun channelReadComplete(ctx: ChannelHandlerContext) {
        val game = gameChannel
        if (game != null) {
            game.flush()
            ctx.channel().config().isAutoRead = game.isWritable
        }
        super.channelReadComplete(ctx)
    }

    /**
     * Holds frames that arrived before the loopback connect completed. Bounded because an unbounded
     * queue in front of a connect that may never succeed is just a slower way to run out of memory;
     * overflowing means something is wrong enough that dropping the connection is the honest answer.
     */
    private fun enqueue(ctx: ChannelHandlerContext, content: ByteBuf) {
        if (pendingBytes + content.readableBytes() > MAX_PENDING_BYTES) {
            logger.warn {
                "WebSocket bridge buffered over $MAX_PENDING_BYTES bytes before the game port " +
                    "connect completed; dropping the connection."
            }
            releasePending()
            ctx.close()
            return
        }
        pendingBytes += content.readableBytes()
        pending.addLast(content.retain())
    }

    private fun drainPending(browserChannel: Channel, game: Channel) {
        while (pending.isNotEmpty()) {
            game.write(pending.removeFirst())
        }
        pendingBytes = 0
        game.flush()
        browserChannel.config().isAutoRead = game.isWritable
    }

    private fun releasePending() {
        while (pending.isNotEmpty()) {
            ReferenceCountUtil.release(pending.removeFirst())
        }
        pendingBytes = 0
    }

    override fun channelWritabilityChanged(ctx: ChannelHandlerContext) {
        gameChannel?.config()?.isAutoRead = ctx.channel().isWritable
        super.channelWritabilityChanged(ctx)
    }

    override fun channelInactive(ctx: ChannelHandlerContext) {
        releasePending()
        gameChannel?.let(::closeOnFlush)
        super.channelInactive(ctx)
    }

    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
        if (cause.isRoutineDisconnect()) {
            logger.debug { "WebSocket bridge connection ended: ${cause.javaClass.simpleName}." }
        } else {
            logger.warn(cause) { "WebSocket bridge connection error." }
        }
        releasePending()
        ctx.close()
    }
}

/**
 * The other half of the relay: bytes read off the real loopback game socket become a binary WS
 * frame sent to the browser.
 */
private class GameSocketRelayHandler(
    private val browserChannel: Channel,
    private val client: ClientAddress?,
) : ChannelInboundHandlerAdapter() {
    private val logger = InlineLogger()
    private var relayed = 0L

    override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
        if (msg !is ByteBuf) {
            (msg as? ReferenceCounted)?.release()
            return
        }
        relayed += msg.readableBytes()
        browserChannel.write(BinaryWebSocketFrame(msg))
    }

    override fun channelReadComplete(ctx: ChannelHandlerContext) {
        browserChannel.flush()
        ctx.channel().config().isAutoRead = browserChannel.isWritable
        super.channelReadComplete(ctx)
    }

    override fun channelWritabilityChanged(ctx: ChannelHandlerContext) {
        browserChannel.config().isAutoRead = ctx.channel().isWritable
        super.channelWritabilityChanged(ctx)
    }

    override fun channelInactive(ctx: ChannelHandlerContext) {
        if (relayed == 0L && browserChannel.isActive) {
            logger.info {
                "WebSocket bridge: game port closed a relayed connection from " +
                    "${client?.host ?: "an unknown address"} without sending anything."
            }
        }
        closeWebSocket(browserChannel)
        super.channelInactive(ctx)
    }

    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
        ctx.close()
    }
}

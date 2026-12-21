package org.rsmod.api.net.rsprot.websocket

import com.github.michaelbull.logging.InlineLogger
import io.netty.bootstrap.Bootstrap
import io.netty.bootstrap.ServerBootstrap
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.Channel
import io.netty.channel.ChannelFutureListener
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelInitializer
import io.netty.channel.ChannelOption
import io.netty.channel.SimpleChannelInboundHandler
import io.netty.channel.WriteBufferWaterMark
import io.netty.channel.nio.NioEventLoopGroup
import io.netty.channel.socket.SocketChannel
import io.netty.channel.socket.nio.NioServerSocketChannel
import io.netty.channel.socket.nio.NioSocketChannel
import io.netty.handler.codec.http.HttpObjectAggregator
import io.netty.handler.codec.http.HttpServerCodec
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler
import io.netty.handler.ssl.SslContext
import io.netty.handler.timeout.ReadTimeoutHandler
import io.netty.util.ReferenceCountUtil
import io.netty.util.ReferenceCounted
import jakarta.inject.Inject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.rsmod.api.net.rsprot.websocket.tls.WebSocketTlsManager
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.server.services.Service

/**
 * Bridge that lets a browser webclient (which only speaks WebSocket) connect to this server's
 * existing plain-TCP game port. It understands nothing about the OSRS protocol - it just relays raw
 * bytes both ways between a WebSocket connection and a loopback TCP connection to
 * [ServerConfig.gamePort], exactly as if the bytes had arrived from the real desktop client's TCP
 * socket. All login/js5 multiplexing, ISAAC ciphering, etc. still happens exactly as it does today,
 * inside the existing RSProt pipeline on the other end of that loopback connection.
 *
 * Plain `ws://` unless `websocket.tls` is configured in game.yml: ClientLabs' hosted page only
 * requires `wss://` when it is itself served over `https://` (browsers block an HTTPS page from
 * opening an insecure `ws://` connection - "mixed content"). A local ClientLabs dev instance serves
 * the page over plain `http://`, where that restriction doesn't apply, so a local game server never
 * needs a cert. A *production* ClientLabs host does - see `WebSocketTlsConfig` for the two ways to
 * provide one (automatic via ACME, or your own cert files).
 */
class WebSocketBridgeService @Inject constructor(private val config: ServerConfig) : Service {
    private val logger = InlineLogger()
    private val activeConnections = AtomicInteger()
    private var bossGroup: NioEventLoopGroup? = null
    private var workerGroup: NioEventLoopGroup? = null
    private var channel: Channel? = null
    private var tlsManager: WebSocketTlsManager? = null

    override suspend fun startup() {
        val bridgeConfig = config.webSocket
        if (!bridgeConfig.enabled) {
            logger.info { "WebSocket bridge disabled (websocket.enabled=false in game.yml)." }
            return
        }

        val tlsConfig = bridgeConfig.tls
        var sslContextProvider: (() -> SslContext?)? = null
        if (tlsConfig != null && tlsConfig.enabled) {
            // Suspends until a certificate is actually ready - intentional. Binding a "TLS"
            // listener with nothing to serve would be worse than failing loudly at startup, same
            // as every other misconfiguration this project treats as a startup failure rather
            // than a silent fallback.
            val manager = WebSocketTlsManager(tlsConfig)
            manager.start()
            tlsManager = manager
            sslContextProvider = manager::current
        }

        val boss = NioEventLoopGroup(1)
        val worker = NioEventLoopGroup()
        bossGroup = boss
        workerGroup = worker

        val initializer =
            WebSocketBridgeInitializer(config.gamePort, sslContextProvider, activeConnections)
        val bootstrap =
            ServerBootstrap()
                .group(boss, worker)
                .channel(NioServerSocketChannel::class.java)
                .option(ChannelOption.SO_BACKLOG, SO_BACKLOG)
                .option(ChannelOption.SO_REUSEADDR, true)
                // The relayed stream is a latency-sensitive game protocol made of small writes;
                // Nagle would sit on them waiting for company and add up to 40ms per packet.
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childOption(ChannelOption.AUTO_READ, true)
                .childOption(
                    ChannelOption.WRITE_BUFFER_WATER_MARK,
                    WriteBufferWaterMark(WRITE_WATERMARK_LOW, WRITE_WATERMARK_HIGH),
                )
                .childHandler(initializer)

        channel = bootstrap.bind(bridgeConfig.host, bridgeConfig.port).sync().channel()
        val scheme = if (sslContextProvider != null) "wss" else "ws"
        logger.info {
            "WebSocket bridge listening on $scheme://${bridgeConfig.host}:${bridgeConfig.port}, " +
                "relaying to loopback game port ${config.gamePort}."
        }
    }

    override suspend fun shutdown() {
        val remaining = activeConnections.get()
        if (remaining > 0) {
            logger.info { "WebSocket bridge closing with $remaining connection(s) still open." }
        }
        try {
            channel?.close()?.sync()
        } catch (t: Throwable) {
            logger.error(t) { "WebSocket bridge failed to close its listening channel." }
        }
        // Await the groups rather than firing and forgetting, so the service is genuinely stopped
        // by the time GameBootstrap moves on to the next one.
        val boss = bossGroup?.shutdownGracefully(SHUTDOWN_QUIET_MS, SHUTDOWN_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        val worker = workerGroup?.shutdownGracefully(SHUTDOWN_QUIET_MS, SHUTDOWN_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        boss?.await(SHUTDOWN_AWAIT_MS)
        worker?.await(SHUTDOWN_AWAIT_MS)
        tlsManager?.stop()
    }

    private companion object {
        const val SO_BACKLOG = 128
        const val WRITE_WATERMARK_LOW = 32 * 1024
        const val WRITE_WATERMARK_HIGH = 64 * 1024
        const val SHUTDOWN_QUIET_MS = 0L
        const val SHUTDOWN_TIMEOUT_MS = 2_000L
        const val SHUTDOWN_AWAIT_MS = 5_000L
    }
}

private class WebSocketBridgeInitializer(
    private val gamePort: Int,
    /**
     * Read fresh per connection, not captured once - so a background certificate renewal is picked
     * up by the next connection with no restart. Null means TLS is off entirely.
     */
    private val sslContextProvider: (() -> SslContext?)?,
    private val activeConnections: AtomicInteger,
) : ChannelInitializer<SocketChannel>() {
    override fun initChannel(ch: SocketChannel) {
        val wsConfig =
            WebSocketServerProtocolConfig.newBuilder()
                .websocketPath("/")
                .checkStartsWith(true)
                .handleCloseFrames(true)
                .maxFramePayloadLength(MAX_FRAME_BYTES)
                .build()
        val pipeline = ch.pipeline()
        val sslContext = sslContextProvider?.invoke()
        if (sslContext != null) {
            pipeline.addLast(sslContext.newHandler(ch.alloc()))
        }
        pipeline
            // Dropped again once the upgrade completes. Without it a socket that connects and then
            // says nothing holds a connection, and a loopback game port slot, indefinitely.
            .addLast(HANDSHAKE_TIMEOUT_HANDLER, ReadTimeoutHandler(HANDSHAKE_TIMEOUT_SECONDS))
            .addLast(HttpServerCodec())
            .addLast(HttpObjectAggregator(MAX_HANDSHAKE_BYTES))
            .addLast(WebSocketServerProtocolHandler(wsConfig))
            .addLast(WebSocketRelayHandler(gamePort, activeConnections))
    }

    companion object {
        const val HANDSHAKE_TIMEOUT_HANDLER = "handshake-timeout"
        const val HANDSHAKE_TIMEOUT_SECONDS = 15
        const val MAX_HANDSHAKE_BYTES = 16 * 1024
        const val MAX_FRAME_BYTES = 64 * 1024
    }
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
private class WebSocketRelayHandler(
    private val gamePort: Int,
    private val activeConnections: AtomicInteger,
) : SimpleChannelInboundHandler<WebSocketFrame>() {
    private val logger = InlineLogger()
    private val pending = ArrayDeque<ByteBuf>()
    private var pendingBytes = 0
    private var gameChannel: Channel? = null

    override fun channelActive(ctx: ChannelHandlerContext) {
        activeConnections.incrementAndGet()
        super.channelActive(ctx)
    }

    override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
        if (evt !is WebSocketServerProtocolHandler.HandshakeComplete) {
            super.userEventTriggered(ctx, evt)
            return
        }
        ctx.pipeline().remove(WebSocketBridgeInitializer.HANDSHAKE_TIMEOUT_HANDLER)

        val browserChannel = ctx.channel()
        Bootstrap()
            .group(browserChannel.eventLoop())
            .channel(NioSocketChannel::class.java)
            .option(ChannelOption.TCP_NODELAY, true)
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
            .option(
                ChannelOption.WRITE_BUFFER_WATER_MARK,
                WriteBufferWaterMark(WRITE_WATERMARK_LOW, WRITE_WATERMARK_HIGH),
            )
            .handler(
                object : ChannelInitializer<SocketChannel>() {
                    override fun initChannel(ch: SocketChannel) {
                        ch.pipeline().addLast(GameSocketRelayHandler(browserChannel))
                    }
                },
            )
            .connect(LOOPBACK_HOST, gamePort)
            .addListener(
                ChannelFutureListener { future ->
                    if (future.isSuccess) {
                        gameChannel = future.channel()
                        drainPending(browserChannel, future.channel())
                    } else {
                        logger.warn(future.cause()) {
                            "WebSocket bridge could not reach loopback game port $gamePort."
                        }
                        releasePending()
                        browserChannel.close()
                    }
                },
            )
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
        game.writeAndFlush(msg.content().retain())
        ctx.channel().config().isAutoRead = game.isWritable
    }

    /**
     * Holds frames that arrived before the loopback connect completed. Bounded because an unbounded
     * queue in front of a connect that may never succeed is just a slower way to run out of memory;
     * overflowing means something is wrong enough that dropping the connection is the honest answer.
     */
    private fun enqueue(ctx: ChannelHandlerContext, content: ByteBuf) {
        if (pendingBytes + content.readableBytes() > MAX_PENDING_BYTES) {
            logger.warn {
                "WebSocket bridge buffered over $MAX_PENDING_BYTES bytes before the loopback " +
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
        activeConnections.decrementAndGet()
        releasePending()
        gameChannel?.let(::closeOnFlush)
        super.channelInactive(ctx)
    }

    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
        logger.warn(cause) { "WebSocket bridge connection error." }
        releasePending()
        ctx.close()
    }

    private companion object {
        const val LOOPBACK_HOST = "127.0.0.1"
        const val CONNECT_TIMEOUT_MS = 5_000
        const val MAX_PENDING_BYTES = 256 * 1024
        const val WRITE_WATERMARK_LOW = 32 * 1024
        const val WRITE_WATERMARK_HIGH = 64 * 1024
    }
}

/**
 * The other half of the relay: bytes read off the real loopback game socket become a binary WS
 * frame sent to the browser.
 */
private class GameSocketRelayHandler(private val browserChannel: Channel) :
    ChannelInboundHandlerAdapter() {
    override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
        if (msg !is ByteBuf) {
            (msg as? ReferenceCounted)?.release()
            return
        }
        browserChannel.writeAndFlush(BinaryWebSocketFrame(msg))
        ctx.channel().config().isAutoRead = browserChannel.isWritable
    }

    override fun channelWritabilityChanged(ctx: ChannelHandlerContext) {
        browserChannel.config().isAutoRead = ctx.channel().isWritable
        super.channelWritabilityChanged(ctx)
    }

    override fun channelInactive(ctx: ChannelHandlerContext) {
        closeOnFlush(browserChannel)
        super.channelInactive(ctx)
    }

    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
        ctx.close()
    }
}

/** Lets whatever is already queued reach the peer before the socket goes away. */
private fun closeOnFlush(channel: Channel) {
    if (channel.isActive) {
        channel.writeAndFlush(Unpooled.EMPTY_BUFFER).addListener(ChannelFutureListener.CLOSE)
    } else {
        channel.close()
    }
}

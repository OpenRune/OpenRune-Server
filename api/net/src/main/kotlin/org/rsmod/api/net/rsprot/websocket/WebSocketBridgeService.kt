package org.rsmod.api.net.rsprot.websocket

import com.github.michaelbull.logging.InlineLogger
import io.netty.bootstrap.ServerBootstrap
import io.netty.buffer.Unpooled
import io.netty.channel.Channel
import io.netty.channel.ChannelFutureListener
import io.netty.channel.ChannelHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelInitializer
import io.netty.channel.ChannelOption
import io.netty.channel.SimpleChannelInboundHandler
import io.netty.channel.WriteBufferWaterMark
import io.netty.channel.group.ChannelGroup
import io.netty.channel.group.DefaultChannelGroup
import io.netty.channel.nio.NioEventLoopGroup
import io.netty.channel.socket.SocketChannel
import io.netty.channel.socket.nio.NioServerSocketChannel
import io.netty.handler.codec.http.DefaultFullHttpResponse
import io.netty.handler.codec.http.FullHttpRequest
import io.netty.handler.codec.http.HttpHeaderNames
import io.netty.handler.codec.http.HttpObjectAggregator
import io.netty.handler.codec.http.HttpResponseStatus
import io.netty.handler.codec.http.HttpServerCodec
import io.netty.handler.codec.http.HttpVersion
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame
import io.netty.handler.codec.http.websocketx.PingWebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketCloseStatus
import io.netty.handler.codec.http.websocketx.WebSocketFrameAggregator
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler
import io.netty.handler.ssl.SslContext
import io.netty.handler.timeout.IdleState
import io.netty.handler.timeout.IdleStateEvent
import io.netty.handler.timeout.IdleStateHandler
import io.netty.handler.timeout.ReadTimeoutHandler
import io.netty.util.concurrent.GlobalEventExecutor
import jakarta.inject.Inject
import jakarta.inject.Provider
import java.util.concurrent.TimeUnit
import net.rsprot.protocol.api.NetworkService
import org.rsmod.api.net.rsprot.websocket.tls.WebSocketTlsManager
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.game.entity.Player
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
class WebSocketBridgeService
@Inject
constructor(
    private val config: ServerConfig,
    private val networkService: Provider<NetworkService<Player>>,
) : Service {
    private val logger = InlineLogger()
    private val connections: ChannelGroup = DefaultChannelGroup(GlobalEventExecutor.INSTANCE)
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

        val limiter =
            BridgeConnectionLimiter(
                maxTotal = bridgeConfig.maxConnections,
                maxPerAddress = bridgeConfig.maxConnectionsPerAddress,
            )

        val boss = NioEventLoopGroup(1)
        val worker = NioEventLoopGroup()
        bossGroup = boss
        workerGroup = worker

        val initializer =
            WebSocketBridgeInitializer(
                sslContextProvider = sslContextProvider,
                limiter = limiter,
                connections = connections,
                addressResolver = ClientAddressResolver(bridgeConfig.trustedProxies),
                originAllowlist = OriginAllowlist(bridgeConfig.allowedOrigins),
                gameHandler = gameHandlerFactory(),
            )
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
        logStartup(sslContextProvider != null)
    }

    private fun gameHandlerFactory(): () -> ChannelHandler {
        val bridgeConfig = config.webSocket
        if (bridgeConfig.directPipeline) {
            val installer = RsprotPipelineInstaller(networkService.get())
            return { WebSocketDirectPipelineHandler(installer, bridgeConfig.port) }
        }
        val connector = LoopbackGameConnector(config.gamePort, bridgeConfig.proxyProtocol)
        return {
            WebSocketRelayHandler(
                connector = connector,
                proxyProtocol = bridgeConfig.proxyProtocol,
                bridgePort = bridgeConfig.port,
            )
        }
    }

    private fun logStartup(tls: Boolean) {
        val bridgeConfig = config.webSocket
        val scheme = if (tls) "wss" else "ws"
        val target =
            if (bridgeConfig.directPipeline) {
                "running the game pipeline directly on each connection"
            } else {
                "relaying to loopback game port ${config.gamePort}"
            }
        logger.info {
            "WebSocket bridge listening on $scheme://${bridgeConfig.host}:${bridgeConfig.port}, " +
                "$target."
        }
        if (!bridgeConfig.directPipeline && !bridgeConfig.proxyProtocol) {
            logger.warn {
                "WebSocket bridge is not sending PROXY headers (websocket.proxy-protocol=false); " +
                    "every browser player counts against 127.0.0.1's connection limit."
            }
        }
        if (bridgeConfig.allowedOrigins.isEmpty()) {
            logger.info {
                "WebSocket bridge accepts any Origin; set websocket.allowed-origins to the pages " +
                    "allowed to open connections."
            }
        }
    }

    override suspend fun shutdown() {
        try {
            channel?.close()?.sync()
        } catch (t: Throwable) {
            logger.error(t) { "WebSocket bridge failed to close its listening channel." }
        }
        closePlayerConnections()
        // Await the groups rather than firing and forgetting, so the service is genuinely stopped
        // by the time GameBootstrap moves on to the next one.
        val boss = bossGroup?.shutdownGracefully(SHUTDOWN_QUIET_MS, SHUTDOWN_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        val worker = workerGroup?.shutdownGracefully(SHUTDOWN_QUIET_MS, SHUTDOWN_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        boss?.await(SHUTDOWN_AWAIT_MS)
        worker?.await(SHUTDOWN_AWAIT_MS)
        tlsManager?.stop()
    }

    private fun closePlayerConnections() {
        if (connections.isEmpty()) {
            return
        }
        logger.info { "WebSocket bridge closing ${connections.size} connection(s) still open." }
        try {
            connections.writeAndFlush(CloseWebSocketFrame(WebSocketCloseStatus.SERVICE_RESTART))
            connections.close().await(SHUTDOWN_CLOSE_AWAIT_MS)
        } catch (t: Throwable) {
            logger.warn(t) { "WebSocket bridge could not close its connections cleanly." }
        }
    }

    private companion object {
        const val SO_BACKLOG = 128
        const val WRITE_WATERMARK_LOW = 32 * 1024
        const val WRITE_WATERMARK_HIGH = 64 * 1024
        const val SHUTDOWN_QUIET_MS = 0L
        const val SHUTDOWN_TIMEOUT_MS = 2_000L
        const val SHUTDOWN_AWAIT_MS = 5_000L
        const val SHUTDOWN_CLOSE_AWAIT_MS = 2_000L
    }
}

private class WebSocketBridgeInitializer(
    /**
     * Read fresh per connection, not captured once - so a background certificate renewal is picked
     * up by the next connection with no restart. Null means TLS is off entirely.
     */
    private val sslContextProvider: (() -> SslContext?)?,
    private val limiter: BridgeConnectionLimiter,
    private val connections: ChannelGroup,
    private val addressResolver: ClientAddressResolver,
    private val originAllowlist: OriginAllowlist,
    private val gameHandler: () -> ChannelHandler,
) : ChannelInitializer<SocketChannel>() {
    override fun initChannel(ch: SocketChannel) {
        val wsConfig =
            WebSocketServerProtocolConfig.newBuilder()
                .websocketPath("/")
                .checkStartsWith(true)
                .handleCloseFrames(true)
                .maxFramePayloadLength(MAX_FRAME_BYTES)
                .build()
        connections.add(ch)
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
        if (originAllowlist.enforced) {
            pipeline.addLast(OriginFilterHandler(originAllowlist))
        }
        pipeline
            .addLast(WebSocketServerProtocolHandler(wsConfig))
            .addLast(ConnectionGuardHandler(limiter, addressResolver))
            .addLast(IdleStateHandler(0, 0, KEEPALIVE_SECONDS))
            .addLast(WebSocketKeepAliveHandler())
            .addLast(WebSocketFrameAggregator(MAX_MESSAGE_BYTES))
            .addLast(gameHandler())
    }

    companion object {
        const val HANDSHAKE_TIMEOUT_HANDLER = "handshake-timeout"
        const val HANDSHAKE_TIMEOUT_SECONDS = 15
        const val MAX_HANDSHAKE_BYTES = 16 * 1024
        const val MAX_FRAME_BYTES = 64 * 1024
        const val MAX_MESSAGE_BYTES = 256 * 1024

        const val KEEPALIVE_SECONDS = 20
    }
}

private class OriginFilterHandler(private val allowlist: OriginAllowlist) :
    SimpleChannelInboundHandler<FullHttpRequest>(false) {
    private val logger = InlineLogger()

    override fun channelRead0(ctx: ChannelHandlerContext, msg: FullHttpRequest) {
        val origin = msg.headers().get(HttpHeaderNames.ORIGIN)
        if (allowlist.allows(origin)) {
            ctx.fireChannelRead(msg)
            return
        }
        msg.release()
        logger.debug { "WebSocket bridge refused a handshake from origin '$origin'." }
        val response =
            DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1,
                HttpResponseStatus.FORBIDDEN,
                Unpooled.EMPTY_BUFFER,
            )
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, 0)
        ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE)
    }
}

private class ConnectionGuardHandler(
    private val limiter: BridgeConnectionLimiter,
    private val addressResolver: ClientAddressResolver,
) : ChannelInboundHandlerAdapter() {
    private val logger = InlineLogger()
    private var counted = false
    private var countedHost: String? = null

    override fun channelActive(ctx: ChannelHandlerContext) {
        if (!limiter.acceptConnection()) {
            logger.warn { "WebSocket bridge refused a connection: the listener is full." }
            ctx.close()
            return
        }
        counted = true
        val early = addressResolver.earlyHost(ctx.channel().remoteAddress())
        if (early != null && !acquire(ctx, early)) {
            return
        }
        super.channelActive(ctx)
    }

    override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
        if (evt is WebSocketServerProtocolHandler.HandshakeComplete && !onHandshake(ctx, evt)) {
            return
        }
        super.userEventTriggered(ctx, evt)
    }

    private fun onHandshake(
        ctx: ChannelHandlerContext,
        handshake: WebSocketServerProtocolHandler.HandshakeComplete,
    ): Boolean {
        val pipeline = ctx.pipeline()
        if (pipeline.get(WebSocketBridgeInitializer.HANDSHAKE_TIMEOUT_HANDLER) != null) {
            pipeline.remove(WebSocketBridgeInitializer.HANDSHAKE_TIMEOUT_HANDLER)
        }
        val channel = ctx.channel()
        val client = addressResolver.resolve(channel.remoteAddress(), handshake.requestHeaders())
        if (client != null) {
            channel.attr(CLIENT_ADDRESS_KEY).set(client)
        }
        if (countedHost != null || client == null) {
            return true
        }
        return acquire(ctx, client.host)
    }

    private fun acquire(ctx: ChannelHandlerContext, host: String): Boolean {
        if (limiter.acquireAddress(host)) {
            countedHost = host
            return true
        }
        logger.info { "WebSocket bridge refused $host: too many connections from that address." }
        closeWebSocket(ctx.channel(), WebSocketCloseStatus.TRY_AGAIN_LATER)
        return false
    }

    override fun channelInactive(ctx: ChannelHandlerContext) {
        if (counted) {
            limiter.releaseConnection()
            counted = false
        }
        countedHost?.let {
            limiter.releaseAddress(it)
            countedHost = null
        }
        super.channelInactive(ctx)
    }
}

private class WebSocketKeepAliveHandler : ChannelInboundHandlerAdapter() {
    private var upgraded = false

    override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
        if (evt is WebSocketServerProtocolHandler.HandshakeComplete) {
            upgraded = true
        } else if (evt is IdleStateEvent && evt.state() == IdleState.ALL_IDLE) {
            if (upgraded) {
                ctx.writeAndFlush(PingWebSocketFrame())
            }
            return
        }
        super.userEventTriggered(ctx, evt)
    }
}

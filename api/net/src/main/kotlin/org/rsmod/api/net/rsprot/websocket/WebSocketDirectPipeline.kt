package org.rsmod.api.net.rsprot.websocket

import com.github.michaelbull.logging.InlineLogger
import io.netty.buffer.ByteBuf
import io.netty.channel.Channel
import io.netty.channel.ChannelDuplexHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelPipeline
import io.netty.channel.ChannelPromise
import io.netty.channel.SimpleChannelInboundHandler
import io.netty.handler.codec.haproxy.HAProxyProtocolVersion
import io.netty.handler.codec.haproxy.HAProxyProxiedProtocol
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketCloseStatus
import io.netty.handler.codec.http.websocketx.WebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler
import io.netty.util.NetUtil
import io.netty.util.ReferenceCountUtil
import java.net.InetSocketAddress
import net.rsprot.protocol.api.LoginChannelInitializer
import net.rsprot.protocol.api.NetworkService
import org.jire.netty.haproxy.HAProxyAttribute
import org.jire.netty.haproxy.HAProxyAttributes

private const val WEBSOCKET_BYTES_HANDLER = "websocket-bytes"
private const val LOOPBACK_V4 = "127.0.0.1"
private const val LOOPBACK_V6 = "::1"

internal fun interface GamePipelineInstaller {
    fun install(pipeline: ChannelPipeline)
}

internal class RsprotPipelineInstaller<R>(private val networkService: NetworkService<R>) :
    GamePipelineInstaller {
    override fun install(pipeline: ChannelPipeline) {
        pipeline.addLast(LoginChannelInitializer(networkService))
    }
}

internal class WebSocketDirectPipelineHandler(
    private val installer: GamePipelineInstaller,
    private val bridgePort: Int,
) : SimpleChannelInboundHandler<WebSocketFrame>() {
    private val logger = InlineLogger()
    private val pending = ArrayDeque<ByteBuf>()

    override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
        if (evt is WebSocketServerProtocolHandler.HandshakeComplete) {
            install(ctx)
            return
        }
        super.userEventTriggered(ctx, evt)
    }

    override fun channelRead0(ctx: ChannelHandlerContext, msg: WebSocketFrame) {
        if (msg !is BinaryWebSocketFrame) {
            return
        }
        pending.addLast(msg.content().retain())
    }

    private fun install(ctx: ChannelHandlerContext) {
        val channel = ctx.channel()
        stampClientAddress(channel, channel.attr(CLIENT_ADDRESS_KEY).get(), bridgePort)

        val pipeline = ctx.pipeline()
        pipeline.replace(this, WEBSOCKET_BYTES_HANDLER, WebSocketByteCodec())
        installer.install(pipeline)

        val codec = pipeline.context(WEBSOCKET_BYTES_HANDLER)
        if (codec == null) {
            releasePending()
            channel.close()
            return
        }
        while (pending.isNotEmpty()) {
            codec.fireChannelRead(pending.removeFirst())
        }
        codec.fireChannelReadComplete()
    }

    private fun releasePending() {
        while (pending.isNotEmpty()) {
            ReferenceCountUtil.release(pending.removeFirst())
        }
    }

    override fun channelInactive(ctx: ChannelHandlerContext) {
        releasePending()
        super.channelInactive(ctx)
    }

    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
        if (cause.isRoutineDisconnect()) {
            logger.debug { "WebSocket connection ended: ${cause.javaClass.simpleName}." }
        } else {
            logger.warn(cause) { "WebSocket connection error before the game pipeline was built." }
        }
        releasePending()
        ctx.close()
    }
}

private fun stampClientAddress(channel: Channel, client: ClientAddress?, bridgePort: Int) {
    val host = client?.host ?: return
    val peer = (channel.remoteAddress() as? InetSocketAddress)?.address?.hostAddress
    if (host == peer?.substringBefore('%')) {
        return
    }
    val ipv4 = NetUtil.isValidIpV4Address(host)
    val local = (channel.localAddress() as? InetSocketAddress)
    val localHost = local?.address?.hostAddress?.substringBefore('%')
    val matching = localHost?.takeIf { NetUtil.isValidIpV4Address(it) == ipv4 }
    val attribute =
        HAProxyAttribute(
            HAProxyProtocolVersion.V2,
            if (ipv4) HAProxyProxiedProtocol.TCP4 else HAProxyProxiedProtocol.TCP6,
            host,
            client.port,
            matching ?: if (ipv4) LOOPBACK_V4 else LOOPBACK_V6,
            if (matching != null) local.port else bridgePort,
        )
    with(HAProxyAttributes) { channel.haproxyAttribute = attribute }
}

private class WebSocketByteCodec : ChannelDuplexHandler() {
    override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
        if (msg !is WebSocketFrame) {
            ctx.fireChannelRead(msg)
            return
        }
        if (msg !is BinaryWebSocketFrame) {
            msg.release()
            return
        }
        val content = msg.content().retain()
        msg.release()
        ctx.fireChannelRead(content)
    }

    override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
        if (msg is ByteBuf) {
            ctx.write(BinaryWebSocketFrame(msg), promise)
        } else {
            ctx.write(msg, promise)
        }
    }

    override fun close(ctx: ChannelHandlerContext, promise: ChannelPromise) {
        if (!ctx.channel().isActive) {
            ctx.close(promise)
            return
        }
        val close = CloseWebSocketFrame(WebSocketCloseStatus.NORMAL_CLOSURE)
        ctx.writeAndFlush(close).addListener { ctx.close(promise) }
    }
}

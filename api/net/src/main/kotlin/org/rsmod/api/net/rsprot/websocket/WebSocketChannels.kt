package org.rsmod.api.net.rsprot.websocket

import io.netty.buffer.Unpooled
import io.netty.channel.Channel
import io.netty.channel.ChannelFutureListener
import io.netty.handler.codec.DecoderException
import io.netty.handler.codec.TooLongFrameException
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame
import io.netty.handler.codec.http.websocketx.CorruptedWebSocketFrameException
import io.netty.handler.codec.http.websocketx.WebSocketCloseStatus
import io.netty.handler.codec.http.websocketx.WebSocketHandshakeException
import io.netty.handler.timeout.TimeoutException
import io.netty.util.AttributeKey
import java.io.IOException

internal val CLIENT_ADDRESS_KEY: AttributeKey<ClientAddress> =
    AttributeKey.valueOf("openrune.websocket.client-address")

/** Lets whatever is already queued reach the peer before the socket goes away. */
internal fun closeOnFlush(channel: Channel) {
    if (channel.isActive) {
        channel.writeAndFlush(Unpooled.EMPTY_BUFFER).addListener(ChannelFutureListener.CLOSE)
    } else {
        channel.close()
    }
}

internal fun closeWebSocket(
    channel: Channel,
    status: WebSocketCloseStatus = WebSocketCloseStatus.NORMAL_CLOSURE,
) {
    if (!channel.isActive) {
        channel.close()
        return
    }
    channel.writeAndFlush(CloseWebSocketFrame(status)).addListener(ChannelFutureListener.CLOSE)
}

internal fun Throwable.isRoutineDisconnect(): Boolean =
    this is IOException ||
        this is TimeoutException ||
        this is CorruptedWebSocketFrameException ||
        this is WebSocketHandshakeException ||
        this is TooLongFrameException ||
        (this is DecoderException && cause?.isRoutineDisconnect() == true)

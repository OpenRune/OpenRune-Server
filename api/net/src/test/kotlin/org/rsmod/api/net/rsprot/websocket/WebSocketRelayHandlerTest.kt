package org.rsmod.api.net.rsprot.websocket

import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.Channel
import io.netty.channel.ChannelFuture
import io.netty.channel.ChannelHandler
import io.netty.channel.ChannelPromise
import io.netty.channel.embedded.EmbeddedChannel
import io.netty.handler.codec.haproxy.HAProxyMessage
import io.netty.handler.codec.haproxy.HAProxyMessageDecoder
import io.netty.handler.codec.haproxy.HAProxyMessageEncoder
import io.netty.handler.codec.http.DefaultHttpHeaders
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WebSocketRelayHandlerTest {
    @Test
    fun `the game port is told who the browser is before it is told anything else`() {
        val connector = FakeGameConnector()
        val browser = relay(connector)

        browser.pipeline().fireUserEventTriggered(handshake())
        browser.writeInbound(binaryFrame(14, 1, 2))

        val header = decodeProxyHeader(connector.game.readOutbound())
        assertEquals("203.0.113.9", header.sourceAddress())
        assertEquals(51000, header.sourcePort())
        assertArrayEquals(byteArrayOf(14, 1, 2), connector.game.readOutbound<ByteBuf>().bytes())
        header.release()
    }

    @Test
    fun `frames sent before the connect lands reach the game port in order`() {
        val connector = FakeGameConnector(deferConnect = true)
        val browser = relay(connector)

        browser.pipeline().fireUserEventTriggered(handshake())
        browser.writeInbound(binaryFrame(1))
        browser.writeInbound(binaryFrame(2))
        assertNull(connector.game.readOutbound<Any>())

        connector.completeConnect()

        decodeProxyHeader(connector.game.readOutbound()).release()
        assertArrayEquals(byteArrayOf(1), connector.game.readOutbound<ByteBuf>().bytes())
        assertArrayEquals(byteArrayOf(2), connector.game.readOutbound<ByteBuf>().bytes())
    }

    @Test
    fun `bytes from the game port come back as binary frames`() {
        val connector = FakeGameConnector()
        val browser = relay(connector)
        browser.pipeline().fireUserEventTriggered(handshake())

        connector.game.writeInbound(Unpooled.wrappedBuffer(byteArrayOf(5, 6, 7)))

        val frame = browser.readOutbound<BinaryWebSocketFrame>()
        assertArrayEquals(byteArrayOf(5, 6, 7), frame.content().bytes())
        frame.release()
    }

    @Test
    fun `the browser is sent a close frame when the game socket goes away`() {
        val connector = FakeGameConnector()
        val browser = relay(connector)
        browser.pipeline().fireUserEventTriggered(handshake())

        connector.game.close()

        val close = browser.readOutbound<Any>()
        assertTrue(close is CloseWebSocketFrame, "expected a close frame, got $close")
        (close as CloseWebSocketFrame).release()
    }

    @Test
    fun `text frames are not relayed`() {
        val connector = FakeGameConnector()
        val browser = relay(connector)
        browser.pipeline().fireUserEventTriggered(handshake())
        decodeProxyHeader(connector.game.readOutbound()).release()

        browser.writeInbound(TextWebSocketFrame("hello"))

        assertNull(connector.game.readOutbound<Any>())
    }

    @Test
    fun `no header is sent when the bridge is configured without the proxy protocol`() {
        val connector = FakeGameConnector()
        val browser = relay(connector, proxyProtocol = false)
        browser.pipeline().fireUserEventTriggered(handshake())

        browser.writeInbound(binaryFrame(14))

        assertArrayEquals(byteArrayOf(14), connector.game.readOutbound<ByteBuf>().bytes())
    }

    private fun relay(connector: FakeGameConnector, proxyProtocol: Boolean = true): EmbeddedChannel {
        val handler = WebSocketRelayHandler(connector, proxyProtocol, BRIDGE_PORT)
        val channel = EmbeddedChannel(handler)
        channel.attr(CLIENT_ADDRESS_KEY).set(ClientAddress("203.0.113.9", 51000))
        return channel
    }

    private fun handshake(): WebSocketServerProtocolHandler.HandshakeComplete =
        WebSocketServerProtocolHandler.HandshakeComplete("/", DefaultHttpHeaders(), null)

    private fun binaryFrame(vararg bytes: Int): BinaryWebSocketFrame =
        BinaryWebSocketFrame(Unpooled.wrappedBuffer(bytes.map(Int::toByte).toByteArray()))

    private fun decodeProxyHeader(encoded: ByteBuf): HAProxyMessage {
        val decoder = EmbeddedChannel(HAProxyMessageDecoder())
        decoder.writeInbound(encoded)
        val message = decoder.readInbound<HAProxyMessage>()
        decoder.finish()
        return message
    }

    private fun ByteBuf.bytes(): ByteArray =
        ByteArray(readableBytes()).also { getBytes(readerIndex(), it) }

    private companion object {
        const val BRIDGE_PORT = 8091
    }
}

private class FakeGameConnector(private val deferConnect: Boolean = false) : GameChannelConnector {
    lateinit var game: EmbeddedChannel
        private set

    private var pending: ChannelPromise? = null

    override fun connect(browser: Channel, gameHandler: ChannelHandler): ChannelFuture {
        game = EmbeddedChannel(HAProxyMessageEncoder.INSTANCE, gameHandler)
        if (!deferConnect) {
            return game.newSucceededFuture()
        }
        val promise = game.newPromise()
        pending = promise
        return promise
    }

    fun completeConnect() {
        pending?.setSuccess()
    }
}

package org.rsmod.api.net.rsprot.websocket

import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelPipeline
import io.netty.channel.embedded.EmbeddedChannel
import io.netty.handler.codec.http.DefaultHttpHeaders
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler
import org.jire.netty.haproxy.HAProxyAttributes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WebSocketDirectPipelineHandlerTest {
    @Test
    fun `frames that arrive before the handshake still reach the game pipeline, in order`() {
        val installer = CapturingInstaller()
        val channel = direct(installer)

        channel.writeInbound(binaryFrame(14, 1))
        channel.writeInbound(binaryFrame(2))
        assertTrue(installer.received.isEmpty())

        channel.pipeline().fireUserEventTriggered(handshake())

        assertEquals(listOf(listOf(14, 1), listOf(2)), installer.received)
    }

    @Test
    fun `frames become bytes for the game pipeline`() {
        val installer = CapturingInstaller()
        val channel = direct(installer)
        channel.pipeline().fireUserEventTriggered(handshake())

        channel.writeInbound(binaryFrame(14, 7, 8))

        assertEquals(listOf(listOf(14, 7, 8)), installer.received)
    }

    @Test
    fun `text frames never reach the game pipeline`() {
        val installer = CapturingInstaller()
        val channel = direct(installer)
        channel.pipeline().fireUserEventTriggered(handshake())

        channel.writeInbound(TextWebSocketFrame("hello"))

        assertTrue(installer.received.isEmpty())
    }

    @Test
    fun `bytes written by the game pipeline leave as binary frames`() {
        val installer = CapturingInstaller()
        val channel = direct(installer)
        channel.pipeline().fireUserEventTriggered(handshake())

        installer.context().writeAndFlush(Unpooled.wrappedBuffer(byteArrayOf(5, 6)))

        val frame = channel.readOutbound<BinaryWebSocketFrame>()
        assertEquals(listOf(5, 6), frame.content().toInts())
        frame.release()
    }

    @Test
    fun `closing tells the browser why before the socket goes`() {
        val installer = CapturingInstaller()
        val channel = direct(installer)
        channel.pipeline().fireUserEventTriggered(handshake())

        channel.close()

        val close = channel.readOutbound<Any>()
        assertTrue(close is CloseWebSocketFrame, "expected a close frame, got $close")
        (close as CloseWebSocketFrame).release()
    }

    @Test
    fun `the address behind a proxy is the one rsprot reads`() {
        val channel = direct(CapturingInstaller())

        channel.pipeline().fireUserEventTriggered(handshake())

        assertEquals("203.0.113.9", with(HAProxyAttributes) { channel.sourceHost })
    }

    @Test
    fun `nothing is stamped when the client address was never resolved`() {
        val channel = EmbeddedChannel(WebSocketDirectPipelineHandler(CapturingInstaller(), 8091))

        channel.pipeline().fireUserEventTriggered(handshake())

        assertNull(with(HAProxyAttributes) { channel.haproxyAttribute })
    }

    private fun direct(installer: CapturingInstaller): EmbeddedChannel {
        val channel = EmbeddedChannel(WebSocketDirectPipelineHandler(installer, 8091))
        channel.attr(CLIENT_ADDRESS_KEY).set(ClientAddress("203.0.113.9", 51000))
        return channel
    }

    private fun handshake(): WebSocketServerProtocolHandler.HandshakeComplete =
        WebSocketServerProtocolHandler.HandshakeComplete("/", DefaultHttpHeaders(), null)

    private fun binaryFrame(vararg bytes: Int): BinaryWebSocketFrame =
        BinaryWebSocketFrame(Unpooled.wrappedBuffer(bytes.map(Int::toByte).toByteArray()))

    private fun ByteBuf.toInts(): List<Int> =
        List(readableBytes()) { getByte(readerIndex() + it).toInt() }
}

private class CapturingInstaller : GamePipelineInstaller {
    val received = mutableListOf<List<Int>>()
    private lateinit var context: ChannelHandlerContext

    fun context(): ChannelHandlerContext = context

    override fun install(pipeline: ChannelPipeline) {
        pipeline.addLast(
            object : ChannelInboundHandlerAdapter() {
                override fun handlerAdded(ctx: ChannelHandlerContext) {
                    context = ctx
                }

                override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
                    val buffer = msg as ByteBuf
                    received += List(buffer.readableBytes()) { buffer.getByte(it).toInt() }
                    buffer.release()
                }
            }
        )
    }
}

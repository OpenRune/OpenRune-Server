package org.rsmod.api.net.rsprot.websocket

import io.netty.buffer.ByteBuf
import io.netty.channel.embedded.EmbeddedChannel
import io.netty.handler.codec.haproxy.HAProxyCommand
import io.netty.handler.codec.haproxy.HAProxyMessage
import io.netty.handler.codec.haproxy.HAProxyMessageDecoder
import io.netty.handler.codec.haproxy.HAProxyMessageEncoder
import io.netty.handler.codec.haproxy.HAProxyProtocolVersion
import io.netty.handler.codec.haproxy.HAProxyProxiedProtocol
import java.net.InetAddress
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ProxyProtocolHeaderTest {
    @Test
    fun `a relayed connection is announced as coming from the browser`() {
        val client = ClientAddress("203.0.113.9", 51000)
        val bridge = ClientAddress("198.51.100.1", 8091)

        val decoded = roundTrip(requireNotNull(proxyProtocolHeader(client, bridge, GAME_PORT)))

        assertEquals(HAProxyProtocolVersion.V2, decoded.protocolVersion())
        assertEquals(HAProxyCommand.PROXY, decoded.command())
        assertEquals(HAProxyProxiedProtocol.TCP4, decoded.proxiedProtocol())
        assertEquals("203.0.113.9", decoded.sourceAddress())
        assertEquals(51000, decoded.sourcePort())
        assertEquals("198.51.100.1", decoded.destinationAddress())
        assertEquals(8091, decoded.destinationPort())
        decoded.release()
    }

    @Test
    fun `an ipv6 browser is announced over ipv6`() {
        val client = ClientAddress("2001:db8::1", 51000)
        val bridge = ClientAddress("2001:db8::2", 8091)

        val decoded = roundTrip(requireNotNull(proxyProtocolHeader(client, bridge, GAME_PORT)))

        assertEquals(HAProxyProxiedProtocol.TCP6, decoded.proxiedProtocol())
        assertEquals(InetAddress.getByName("2001:db8::1"), InetAddress.getByName(decoded.sourceAddress()))
        assertEquals(
            InetAddress.getByName("2001:db8::2"),
            InetAddress.getByName(decoded.destinationAddress()),
        )
        decoded.release()
    }

    @Test
    fun `a destination of the wrong family gives way to the loopback the bridge relays over`() {
        val client = ClientAddress("203.0.113.9", 51000)
        val bridge = ClientAddress("2001:db8::2", 8091)

        val decoded = roundTrip(requireNotNull(proxyProtocolHeader(client, bridge, GAME_PORT)))

        assertEquals(HAProxyProxiedProtocol.TCP4, decoded.proxiedProtocol())
        assertEquals("203.0.113.9", decoded.sourceAddress())
        assertEquals("127.0.0.1", decoded.destinationAddress())
        assertEquals(GAME_PORT, decoded.destinationPort())
        decoded.release()
    }

    @Test
    fun `an address that is not an ip literal gets no header at all`() {
        val client = ClientAddress("player.example.com", 51000)

        assertNull(proxyProtocolHeader(client, null, GAME_PORT))
    }

    private fun roundTrip(message: HAProxyMessage): HAProxyMessage {
        val encoder = EmbeddedChannel(HAProxyMessageEncoder.INSTANCE)
        encoder.writeOutbound(message)
        val encoded = encoder.readOutbound<ByteBuf>()
        encoder.finish()

        val decoder = EmbeddedChannel(HAProxyMessageDecoder())
        decoder.writeInbound(encoded)
        val decoded = decoder.readInbound<HAProxyMessage>()
        decoder.finish()
        return decoded
    }

    private companion object {
        const val GAME_PORT = 43594
    }
}

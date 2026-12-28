package org.rsmod.api.net.rsprot.websocket

import io.netty.handler.codec.http.DefaultHttpHeaders
import io.netty.handler.codec.http.HttpHeaders
import java.net.InetAddress
import java.net.InetSocketAddress
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ClientAddressResolverTest {
    @Test
    fun `an unproxied connection is taken at its socket address`() {
        val resolver = ClientAddressResolver(emptyList())

        val resolved = resolver.resolve(peer("203.0.113.9", 51000), forwardedFor("198.51.100.4"))

        assertEquals(ClientAddress("203.0.113.9", 51000), resolved)
    }

    @Test
    fun `a forwarded address is believed only from a trusted proxy`() {
        val resolver = ClientAddressResolver(listOf("10.0.0.0/8"))

        val viaProxy = resolver.resolve(peer("10.1.2.3", 4000), forwardedFor("198.51.100.4"))
        val direct = resolver.resolve(peer("203.0.113.9", 4000), forwardedFor("198.51.100.4"))

        assertEquals(ClientAddress("198.51.100.4", 0), viaProxy)
        assertEquals(ClientAddress("203.0.113.9", 4000), direct)
    }

    @Test
    fun `the last hop no trusted proxy vouches for is the client`() {
        val resolver = ClientAddressResolver(listOf("10.0.0.0/8"))
        val chain = forwardedFor("198.51.100.4, 10.9.9.9, 10.8.8.8")

        val resolved = resolver.resolve(peer("10.1.2.3", 4000), chain)

        assertEquals(ClientAddress("198.51.100.4", 0), resolved)
    }

    @Test
    fun `a chain of nothing but trusted proxies falls back to the one that started it`() {
        val resolver = ClientAddressResolver(listOf("10.0.0.0/8"))
        val chain = forwardedFor("10.9.9.9, 10.8.8.8")

        val resolved = resolver.resolve(peer("10.1.2.3", 4000), chain)

        assertEquals(ClientAddress("10.9.9.9", 0), resolved)
    }

    @Test
    fun `an entry that is not an address is skipped`() {
        val resolver = ClientAddressResolver(listOf("10.0.0.0/8"))
        val chain = forwardedFor("unknown, 198.51.100.4")

        val resolved = resolver.resolve(peer("10.1.2.3", 4000), chain)

        assertEquals(ClientAddress("198.51.100.4", 0), resolved)
    }

    @Test
    fun `ported, bracketed and ipv4-mapped entries reduce to the literal address`() {
        val resolver = ClientAddressResolver(listOf("10.0.0.0/8"))

        val mapped = resolver.resolve(peer("10.1.2.3", 4000), forwardedFor("::ffff:198.51.100.4"))
        val ported = resolver.resolve(peer("10.1.2.3", 4000), forwardedFor("198.51.100.4:51000"))
        val bracketed = resolver.resolve(peer("10.1.2.3", 4000), forwardedFor("[2001:db8::1]:443"))

        assertEquals(ClientAddress("198.51.100.4", 0), mapped)
        assertEquals(ClientAddress("198.51.100.4", 0), ported)
        assertEquals(ClientAddress("2001:db8::1", 0), bracketed)
    }

    @Test
    fun `a bare address outside the trusted range is not a trusted proxy`() {
        val resolver = ClientAddressResolver(listOf("192.0.2.7"))

        val listed = resolver.resolve(peer("192.0.2.7", 4000), forwardedFor("198.51.100.4"))
        val neighbour = resolver.resolve(peer("192.0.2.8", 4000), forwardedFor("198.51.100.4"))

        assertEquals(ClientAddress("198.51.100.4", 0), listed)
        assertEquals(ClientAddress("192.0.2.8", 4000), neighbour)
    }

    @Test
    fun `a peer with no resolved address resolves to nothing`() {
        val resolver = ClientAddressResolver(emptyList())

        val resolved = resolver.resolve(InetSocketAddress.createUnresolved("example.com", 80), null)

        assertNull(resolved)
    }

    private fun peer(host: String, port: Int): InetSocketAddress =
        InetSocketAddress(InetAddress.getByName(host), port)

    private fun forwardedFor(value: String): HttpHeaders =
        DefaultHttpHeaders().add("X-Forwarded-For", value)
}

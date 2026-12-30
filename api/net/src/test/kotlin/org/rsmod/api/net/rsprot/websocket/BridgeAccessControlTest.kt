package org.rsmod.api.net.rsprot.websocket

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BridgeAccessControlTest {
    @Test
    fun `a listener with no limits set never refuses`() {
        val limiter = BridgeConnectionLimiter(maxTotal = 0, maxPerAddress = 0)

        repeat(1000) { assertTrue(limiter.acceptConnection()) }
        repeat(1000) { assertTrue(limiter.acquireAddress("203.0.113.9")) }
    }

    @Test
    fun `connections past the limit are refused until earlier ones are released`() {
        val limiter = BridgeConnectionLimiter(maxTotal = 2, maxPerAddress = 0)

        assertTrue(limiter.acceptConnection())
        assertTrue(limiter.acceptConnection())
        assertFalse(limiter.acceptConnection())

        limiter.releaseConnection()

        assertTrue(limiter.acceptConnection())
    }

    @Test
    fun `one address running out of room leaves another unaffected`() {
        val limiter = BridgeConnectionLimiter(maxTotal = 0, maxPerAddress = 1)

        assertTrue(limiter.acquireAddress("203.0.113.9"))
        assertFalse(limiter.acquireAddress("203.0.113.9"))
        assertTrue(limiter.acquireAddress("198.51.100.4"))

        limiter.releaseAddress("203.0.113.9")

        assertTrue(limiter.acquireAddress("203.0.113.9"))
    }

    @Test
    fun `a refused connection does not consume a slot`() {
        val limiter = BridgeConnectionLimiter(maxTotal = 1, maxPerAddress = 1)

        limiter.acceptConnection()
        repeat(5) { limiter.acceptConnection() }
        limiter.acquireAddress("203.0.113.9")
        repeat(5) { limiter.acquireAddress("203.0.113.9") }

        limiter.releaseConnection()
        limiter.releaseAddress("203.0.113.9")

        assertTrue(limiter.acceptConnection())
        assertTrue(limiter.acquireAddress("203.0.113.9"))
    }

    @Test
    fun `every origin is allowed while the list is empty`() {
        val allowlist = OriginAllowlist(emptyList())

        assertFalse(allowlist.enforced)
        assertTrue(allowlist.allows("https://evil.example"))
        assertTrue(allowlist.allows(null))
    }

    @Test
    fun `only listed origins are allowed once the list has anything in it`() {
        val allowlist = OriginAllowlist(listOf("https://play.example.com/"))

        assertTrue(allowlist.enforced)
        assertTrue(allowlist.allows("https://play.example.com"))
        assertTrue(allowlist.allows("HTTPS://Play.Example.com"))
        assertFalse(allowlist.allows("https://play.example.com.evil.test"))
        assertFalse(allowlist.allows("http://play.example.com"))
        assertFalse(allowlist.allows(null))
    }
}

package org.rsmod.api.net.rsprot.websocket

import io.netty.handler.codec.http.HttpHeaders
import io.netty.util.NetUtil
import java.net.InetSocketAddress
import java.net.SocketAddress

internal data class ClientAddress(val host: String, val port: Int)

internal class ClientAddressResolver(trustedProxies: List<String>) {
    private val trusted: List<CidrRange> = trustedProxies.mapNotNull { CidrRange.parse(it) }

    fun resolve(peer: SocketAddress?, headers: HttpHeaders?): ClientAddress? {
        val socket = peer as? InetSocketAddress ?: return null
        val host = socket.address?.hostAddress?.let(::normalise) ?: return null
        val direct = ClientAddress(host, socket.port)
        if (!isTrusted(host)) {
            return direct
        }
        val forwarded = forwardedFor(headers) ?: return direct
        return ClientAddress(forwarded, UNKNOWN_PORT)
    }

    fun earlyHost(peer: SocketAddress?): String? {
        val socket = peer as? InetSocketAddress ?: return null
        val host = socket.address?.hostAddress?.let(::normalise) ?: return null
        return host.takeIf { !isTrusted(it) }
    }

    private fun forwardedFor(headers: HttpHeaders?): String? {
        if (headers == null) {
            return null
        }
        val hops =
            headers
                .getAll(FORWARDED_FOR_HEADER)
                .flatMap { it.split(',') }
                .mapNotNull(::normalise)
        val client = hops.lastOrNull { !isTrusted(it) } ?: hops.firstOrNull()
        return client ?: headers.get(REAL_IP_HEADER)?.let(::normalise)
    }

    private fun isTrusted(host: String): Boolean {
        if (trusted.isEmpty()) {
            return false
        }
        val bytes = NetUtil.createByteArrayFromIpAddressString(host) ?: return false
        return trusted.any { it.matches(bytes) }
    }

    private companion object {
        const val FORWARDED_FOR_HEADER = "X-Forwarded-For"
        const val REAL_IP_HEADER = "X-Real-IP"
        const val UNKNOWN_PORT = 0
    }
}

private const val IPV4_MAPPED_PREFIX = "::ffff:"

private fun normalise(value: String): String? {
    var host = value.trim()
    if (host.startsWith("[")) {
        val end = host.indexOf(']')
        if (end <= 0) {
            return null
        }
        host = host.substring(1, end)
    } else if (host.count { it == ':' } == 1) {
        host = host.substringBefore(':')
    }
    host = host.substringBefore('%')
    if (host.startsWith(IPV4_MAPPED_PREFIX, ignoreCase = true)) {
        val mapped = host.substring(IPV4_MAPPED_PREFIX.length)
        if (NetUtil.isValidIpV4Address(mapped)) {
            return mapped
        }
    }
    return host.takeIf { NetUtil.isValidIpV4Address(it) || NetUtil.isValidIpV6Address(it) }
}

private class CidrRange(private val address: ByteArray, private val prefix: Int) {
    fun matches(candidate: ByteArray): Boolean {
        if (candidate.size != address.size) {
            return false
        }
        var remaining = prefix
        var index = 0
        while (remaining >= Byte.SIZE_BITS) {
            if (candidate[index] != address[index]) {
                return false
            }
            index++
            remaining -= Byte.SIZE_BITS
        }
        if (remaining == 0) {
            return true
        }
        val mask = (0xFF shl (Byte.SIZE_BITS - remaining)) and 0xFF
        return (candidate[index].toInt() and mask) == (address[index].toInt() and mask)
    }

    companion object {
        fun parse(value: String): CidrRange? {
            val trimmed = value.trim()
            val slash = trimmed.indexOf('/')
            val host = if (slash == -1) trimmed else trimmed.substring(0, slash)
            val bytes = NetUtil.createByteArrayFromIpAddressString(host) ?: return null
            val bits = bytes.size * Byte.SIZE_BITS
            val prefix =
                if (slash == -1) bits else trimmed.substring(slash + 1).toIntOrNull() ?: return null
            return if (prefix in 0..bits) CidrRange(bytes, prefix) else null
        }
    }
}

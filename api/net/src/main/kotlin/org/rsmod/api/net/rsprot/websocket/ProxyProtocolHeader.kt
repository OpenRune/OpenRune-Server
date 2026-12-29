package org.rsmod.api.net.rsprot.websocket

import io.netty.handler.codec.haproxy.HAProxyCommand
import io.netty.handler.codec.haproxy.HAProxyMessage
import io.netty.handler.codec.haproxy.HAProxyProtocolVersion
import io.netty.handler.codec.haproxy.HAProxyProxiedProtocol
import io.netty.util.NetUtil

private const val LOOPBACK_V4 = "127.0.0.1"
private const val LOOPBACK_V6 = "::1"

internal fun proxyProtocolHeader(
    client: ClientAddress,
    destination: ClientAddress?,
    fallbackPort: Int,
): HAProxyMessage? {
    val ipv4 = NetUtil.isValidIpV4Address(client.host)
    if (!ipv4 && !NetUtil.isValidIpV6Address(client.host)) {
        return null
    }
    val matching = destination?.takeIf { NetUtil.isValidIpV4Address(it.host) == ipv4 }
    return HAProxyMessage(
        HAProxyProtocolVersion.V2,
        HAProxyCommand.PROXY,
        if (ipv4) HAProxyProxiedProtocol.TCP4 else HAProxyProxiedProtocol.TCP6,
        client.host,
        matching?.host ?: if (ipv4) LOOPBACK_V4 else LOOPBACK_V6,
        client.port,
        matching?.port ?: fallbackPort,
    )
}

package org.rsmod.api.net.rsprot.websocket

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

internal class BridgeConnectionLimiter(
    private val maxTotal: Int,
    private val maxPerAddress: Int,
) {
    private val total = AtomicInteger()
    private val perAddress = ConcurrentHashMap<String, Int>()

    val active: Int
        get() = total.get()

    fun acceptConnection(): Boolean {
        if (maxTotal <= 0) {
            total.incrementAndGet()
            return true
        }
        while (true) {
            val current = total.get()
            if (current >= maxTotal) {
                return false
            }
            if (total.compareAndSet(current, current + 1)) {
                return true
            }
        }
    }

    fun releaseConnection() {
        total.decrementAndGet()
    }

    fun acquireAddress(host: String): Boolean {
        if (maxPerAddress <= 0) {
            return true
        }
        var acquired = false
        perAddress.compute(host) { _, current ->
            val count = current ?: 0
            if (count >= maxPerAddress) {
                count
            } else {
                acquired = true
                count + 1
            }
        }
        return acquired
    }

    fun releaseAddress(host: String) {
        if (maxPerAddress <= 0) {
            return
        }
        perAddress.compute(host) { _, current ->
            val count = (current ?: 0) - 1
            if (count > 0) count else null
        }
    }
}

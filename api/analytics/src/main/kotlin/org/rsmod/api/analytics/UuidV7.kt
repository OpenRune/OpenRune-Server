package org.rsmod.api.analytics

import java.security.SecureRandom
import java.util.UUID

internal object UuidV7 {
    private val random = SecureRandom()

    fun next(): UUID {
        val timestamp = System.currentTimeMillis()
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        bytes[0] = ((timestamp ushr 40) and 0xFF).toByte()
        bytes[1] = ((timestamp ushr 32) and 0xFF).toByte()
        bytes[2] = ((timestamp ushr 24) and 0xFF).toByte()
        bytes[3] = ((timestamp ushr 16) and 0xFF).toByte()
        bytes[4] = ((timestamp ushr 8) and 0xFF).toByte()
        bytes[5] = (timestamp and 0xFF).toByte()
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x70).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        var msb = 0L
        var lsb = 0L
        for (i in 0..7) {
            msb = (msb shl 8) or (bytes[i].toLong() and 0xFF)
        }
        for (i in 8..15) {
            lsb = (lsb shl 8) or (bytes[i].toLong() and 0xFF)
        }
        return UUID(msb, lsb)
    }
}

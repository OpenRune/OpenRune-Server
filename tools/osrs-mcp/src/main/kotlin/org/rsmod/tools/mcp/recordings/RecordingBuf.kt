package org.rsmod.tools.mcp.recordings

internal class RecordingBuf(private val data: ByteArray, var i: Int = 0) {
    fun remaining(): Int = data.size - i

    fun g1(): Int {
        val v = data[i].toInt() and 0xFF
        i++
        return v
    }

    fun g1Alt1(): Int = (g1() - 128) and 0xFF

    fun g1Alt2(): Int = (-g1()) and 0xFF

    fun g1Alt3(): Int = (128 - g1()) and 0xFF

    fun g2(): Int = (g1() shl 8) or g1()

    fun g2Alt1(): Int {
        val lo = g1()
        val hi = g1()
        return (hi shl 8) or lo
    }

    fun g2Alt2(): Int {
        val hi = g1()
        val lo = (g1() - 128) and 0xFF
        return (hi shl 8) or lo
    }

    fun g2Alt3(): Int {
        val hi = g1()
        val lo = g1()
        return (lo shl 8) or ((hi - 128) and 0xFF)
    }

    fun g3(): Int = (g1() shl 16) or (g1() shl 8) or g1()

    fun g4(): Int = (g2() shl 16) or g2()

    fun g4Alt1(): Int {
        val b0 = g1()
        val b1 = g1()
        val b2 = g1()
        val b3 = g1()
        return (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
    }

    fun g4Alt2(): Int {
        val b1 = g1()
        val b0 = g1()
        val b3 = g1()
        val b2 = g1()
        return (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
    }

    fun g4Alt3(): Int {
        val b2 = g1()
        val b3 = g1()
        val b0 = g1()
        val b1 = g1()
        return (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
    }

    fun g8(): Long = (g4().toLong() shl 32) or (g4().toLong() and 0xFFFFFFFFL)

    fun gjstr(): String {
        val start = i
        while (i < data.size && data[i] != 0.toByte()) {
            i++
        }
        val text = String(data, start, i - start, Charsets.ISO_8859_1)
        if (i < data.size) {
            i++
        }
        return text
    }

    fun gSmart1or2(): Int {
        val peek = data[i].toInt() and 0xFF
        return if (peek < 128) g1() else g2() - 32768
    }

    fun gMidiVarLen(): Int {
        var value = 0
        while (true) {
            val next = g1()
            value = (value shl 7) or (next and 0x7F)
            if (next and 0x80 == 0) {
                return value
            }
        }
    }

    fun gVarInt2(): Int {
        var value = 0
        var bits = 0
        while (true) {
            val next = g1()
            value = value or ((next and 0x7F) shl bits)
            bits += 7
            if (next <= 0x7F) {
                return value
            }
        }
    }

    fun skip(n: Int) {
        i += n
    }

    fun slice(n: Int): RecordingBuf {
        val slice = RecordingBuf(data.copyOfRange(i, i + n))
        i += n
        return slice
    }
}

internal data class CombinedIface(val packed: Int) {
    val interfaceId: Int
        get() {
            val value = packed ushr 16 and 0xFFFF
            return if (value == 0xFFFF) -1 else value
        }

    val componentId: Int
        get() {
            val value = packed and 0xFFFF
            return if (value == 0xFFFF) -1 else value
        }

    override fun toString(): String = "$interfaceId:$componentId"
}

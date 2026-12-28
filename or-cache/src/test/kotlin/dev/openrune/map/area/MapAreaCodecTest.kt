package dev.openrune.map.area

import dev.openrune.map.util.InlineByteBuf
import dev.openrune.map.util.toReadableByteArray
import io.netty.buffer.Unpooled
import it.unimi.dsi.fastutil.bytes.Byte2ObjectOpenHashMap
import it.unimi.dsi.fastutil.shorts.Short2ObjectOpenHashMap
import it.unimi.dsi.fastutil.shorts.ShortSet
import it.unimi.dsi.fastutil.shorts.ShortSets
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MapAreaCodecTest {
    @Test
    fun `all 256 zones and subsequent area sections survive a round trip`() {
        for (zoneCount in listOf(0, 255, 256)) {
            val zones = Byte2ObjectOpenHashMap<ShortSet>()
            repeat(zoneCount) { zones[it.toByte()] = ShortSets.singleton((it % 2 + 1).toShort()) }
            val coords = Short2ObjectOpenHashMap<ShortSet>().apply {
                put(123.toShort(), ShortSets.singleton(3.toShort()))
            }
            val includes = Short2ObjectOpenHashMap<ShortSet>().apply {
                put(4.toShort(), ShortSets.singleton(5.toShort()))
            }
            val excludes = Short2ObjectOpenHashMap<ShortSet>().apply {
                put(6.toShort(), ShortSets.singleton(7.toShort()))
            }
            val expected = MapAreaDefinition(ShortSets.singleton(8.toShort()), zones, coords, includes, excludes)
            val buffer = Unpooled.buffer()
            try {
                MapAreaEncoder.encode(expected, buffer)
                val decoded = MapAreaDecoder.decode(InlineByteBuf(buffer.toReadableByteArray()))
                assertEquals(expected, decoded, "Zone count $zoneCount")
            } finally {
                buffer.release()
            }
        }
    }
}

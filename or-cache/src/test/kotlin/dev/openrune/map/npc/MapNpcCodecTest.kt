package dev.openrune.map.npc

import dev.openrune.map.util.InlineByteBuf
import dev.openrune.map.util.toReadableByteArray
import io.netty.buffer.Unpooled
import it.unimi.dsi.fastutil.longs.LongArrayList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.rsmod.game.map.Direction

class MapNpcCodecTest {
    @Test
    fun `packed definition preserves location and facing`() {
        for (facing in listOf<Direction?>(null) + Direction.entries) {
            val def =
                MapNpcDefinition(
                    id = 17027,
                    localX = 63,
                    localZ = 0,
                    level = 3,
                    facing = facing,
                )
            assertEquals(17027, def.id)
            assertEquals(63, def.localX)
            assertEquals(0, def.localZ)
            assertEquals(3, def.level)
            assertEquals(facing, def.facing)
        }
        assertNull(MapNpcDefinition(1, 2, 3, 0).facing)
    }

    @Test
    fun `map npc list survives a round trip`() {
        val spawns =
            LongArrayList().apply {
                add(MapNpcDefinition(123, 12, 34, 0, Direction.SouthEast).packed)
                add(MapNpcDefinition(456, 1, 2, 1, null).packed)
            }
        val buffer = Unpooled.buffer()
        try {
            MapNpcListEncoder.encode(MapNpcListDefinition(spawns), buffer)
            val decoded = MapNpcListDecoder.decode(InlineByteBuf(buffer.toReadableByteArray()))
            assertEquals(spawns, decoded.packedSpawns)
        } finally {
            buffer.release()
        }
    }
}

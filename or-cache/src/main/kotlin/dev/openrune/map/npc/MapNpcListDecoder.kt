package dev.openrune.map.npc

import dev.openrune.map.util.InlineByteBuf
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongLists

public object MapNpcListDecoder {
    public fun decode(buf: InlineByteBuf): MapNpcListDefinition {
        var cursor = buf.newCursor()

        cursor = buf.readShort(cursor)
        val count = cursor.value
        if (count == 0) {
            return MapNpcListDefinition(LongLists.EMPTY_LIST)
        }

        val npcs = LongArrayList(count)
        repeat(count) {
            cursor = buf.readInt(cursor)
            val high = cursor.value.toLong()

            cursor = buf.readInt(cursor)
            val low = cursor.value.toLong()

            val packed = ((high and 0xFFFFFFFFL) shl 32) or (low and 0xFFFFFFFFL)
            npcs.add(packed)
        }
        return MapNpcListDefinition(npcs)
    }
}

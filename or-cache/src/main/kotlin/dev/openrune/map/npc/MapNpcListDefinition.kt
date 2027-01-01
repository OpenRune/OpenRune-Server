package dev.openrune.map.npc

import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongList

public data class MapNpcListDefinition(public val packedSpawns: LongList) {
    public companion object {
        public fun merge(
            edit: MapNpcListDefinition,
            base: MapNpcListDefinition,
        ): MapNpcListDefinition {
            val merged = LongArrayList(base.packedSpawns.size + edit.packedSpawns.size)
            merged.addAll(base.packedSpawns)
            merged.addAll(edit.packedSpawns)
            return MapNpcListDefinition(merged)
        }
    }
}

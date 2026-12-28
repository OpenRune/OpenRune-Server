package dev.openrune.map

import it.unimi.dsi.fastutil.bytes.Byte2IntArrayMap
import it.unimi.dsi.fastutil.bytes.Byte2IntMap
import it.unimi.dsi.fastutil.bytes.Byte2IntOpenHashMap
import java.util.concurrent.ConcurrentHashMap
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocZoneKey
import org.rsmod.map.zone.ZoneKey

@DslMarker private annotation class GameMapBuilderDslMarker

@GameMapBuilderDslMarker
public class GameMapBuilder {
    public val zoneBuilders: ConcurrentHashMap<Int, ZoneBuilder> = ConcurrentHashMap()

    public val zoneCount: Int
        get() = zoneBuilders.size

    public fun computeIfAbsent(key: ZoneKey, value: () -> ZoneBuilder): ZoneBuilder =
        zoneBuilders.computeIfAbsent(key.packed) { value() }
}

@DslMarker private annotation class ZoneBuilderDslMarker

@ZoneBuilderDslMarker
public class ZoneBuilder {
    private val locs: Byte2IntOpenHashMap = Byte2IntOpenHashMap()
    public val linkBelowLocs: Byte2IntOpenHashMap = Byte2IntOpenHashMap()

    public fun add(x: Int, z: Int, layer: Int, entity: LocEntity) {
        val key = LocZoneKey(x, z, layer)
        locs[key.packed] = entity.packed
    }

    public fun addLinkBelow(x: Int, z: Int, layer: Int, entity: LocEntity) {
        val key = LocZoneKey(x, z, layer)
        linkBelowLocs[key.packed] = entity.packed
    }

    /**
     * Compacts the decoded zone into exactly-sized parallel arrays.
     *
     * A zone holds ~28 locs, which leaves an open-hash map sitting at capacity 64 - two 65-element
     * arrays each, ~421 bytes per zone, and the world has ~177k of them. The array-backed map is
     * ~208 bytes for the same content, and since the static map is never mutated after boot its
     * linear `findKey` scan over 28 contiguous bytes also beats hashing into two sparse arrays.
     */
    public fun build(): Byte2IntMap {
        val size = locs.size
        val keys = ByteArray(size)
        val values = IntArray(size)
        var index = 0
        val iterator = locs.byte2IntEntrySet().fastIterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            keys[index] = entry.byteKey
            values[index] = entry.intValue
            index++
        }
        return Byte2IntArrayMap(keys, values)
    }
}

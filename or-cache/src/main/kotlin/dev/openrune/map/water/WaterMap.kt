package dev.openrune.map.water

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap

/** Which ground-level tiles of the map are water, from their floor overlays. */
public class WaterMap {
    private val zones = Int2LongOpenHashMap()

    public val zoneCount: Int
        get() = zones.size

    public fun isWater(x: Int, z: Int): Boolean {
        val bits = zones.get(zoneKey(x shr 3, z shr 3))
        return bits != 0L && (bits ushr bit(x, z)) and 1L != 0L
    }

    /** Adds a map square's water tiles: a 64-bit mask per zone, indexed as `zoneX * 8 + zoneZ`. */
    @Synchronized
    public fun addSquare(squareX: Int, squareZ: Int, zoneMasks: LongArray) {
        for (index in zoneMasks.indices) {
            val mask = zoneMasks[index]
            if (mask == 0L) {
                continue
            }
            val zoneX = squareX * ZONES_PER_SQUARE + index / ZONES_PER_SQUARE
            val zoneZ = squareZ * ZONES_PER_SQUARE + index % ZONES_PER_SQUARE
            val key = zoneKey(zoneX, zoneZ)
            zones.put(key, zones.get(key) or mask)
        }
    }

    @Synchronized
    public fun clear() {
        zones.clear()
    }

    public companion object {
        public const val ZONES_PER_SQUARE: Int = 8

        /**
         * Floor overlay ids that draw water, as the map file stores them (the overlay id plus
         * one): the ocean, river and lake overlays.
         */
        public fun isWaterOverlay(rawId: Int): Boolean =
            rawId == 6 || rawId == 7 || rawId == 442 || rawId in 444..625

        public fun bit(x: Int, z: Int): Int = ((x and 7) shl 3) or (z and 7)

        private fun zoneKey(zoneX: Int, zoneZ: Int): Int = (zoneX shl 16) or zoneZ
    }
}

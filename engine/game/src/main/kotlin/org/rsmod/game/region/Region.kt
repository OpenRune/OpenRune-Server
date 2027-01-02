package org.rsmod.game.region

import org.rsmod.annotations.InternalApi
import org.rsmod.game.region.util.NormalRegionZoneMap
import org.rsmod.game.region.util.RemappedRegionLocMap
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey

public data class Region(
    public val southWest: CoordGrid,
    public val northEast: CoordGrid,
    public val uid: Int,
    public var slot: Int,
) {
    public var terrainOnly: Boolean = false
    private var remappedLocCoords: RemappedRegionLocMap? = null
    private val normalZones: NormalRegionZoneMap = NormalRegionZoneMap()

    public val normal: NormalRegionZoneMap.ReadOnly
        get() = NormalRegionZoneMap.ReadOnly(normalZones)

    public val zoneLength: Int
        get() = (northEast.x - southWest.x) / ZoneGrid.LENGTH

    public val southWestZone: ZoneKey
        get() = ZoneKey.from(southWest)

    public val northEastZone: ZoneKey
        get() = ZoneKey.from(northEast)

    public fun toZoneList(): List<ZoneKey> = buildList {
        addZones(level = 0)
        addZones(level = 1)
        addZones(level = 2)
        addZones(level = 3)
    }

    public fun toZoneList(level: Int): List<ZoneKey> = buildList { addZones(level) }

    @InternalApi
    public fun remapLocCoords(regionCoords: CoordGrid, normalCoords: CoordGrid) {
        val remapped = remappedLocCoords ?: RemappedRegionLocMap()

        remapped[regionCoords] = normalCoords

        if (this.remappedLocCoords == null) {
            this.remappedLocCoords = remapped
        }
    }

    @InternalApi
    public fun remappedLocCoords(regionCoords: CoordGrid): CoordGrid? {
        val remapped = remappedLocCoords ?: return null
        return remapped[regionCoords].takeIf { it != CoordGrid.NULL }
    }

    @InternalApi
    public fun registerZone(normalZone: RegionZoneCopy, regionZone: ZoneKey) {
        cacheNormalZone(normalZone, regionZone)
    }

    private fun cacheNormalZone(normalZone: RegionZoneCopy, regionZone: ZoneKey) {
        normalZones[normalZone] = regionZone
    }

    /**
     * Drops the zone mappings and loc coord remaps accumulated while this copy was registered.
     * Slots are pooled and a [Region] outlives its registration, so without this a later copy
     * taking the same slot resolves coords through the previous copy's zones.
     */
    @InternalApi
    public fun clear() {
        normalZones.clear()
        remappedLocCoords = null
    }

    private fun MutableList<ZoneKey>.addZones(level: Int) {
        val length = zoneLength
        for (zoneX in 0 until length) {
            for (zoneZ in 0 until length) {
                val coordX = southWest.x + (zoneX * ZoneGrid.LENGTH)
                val coordZ = southWest.z + (zoneZ * ZoneGrid.LENGTH)
                this += ZoneKey.fromAbsolute(coordX, coordZ, level)
            }
        }
    }

    override fun toString(): String =
        "Region(" +
            "slot=$slot, " +
            "uid=$uid, " +
            "zoneCount=($zoneLength x $zoneLength), " +
            "southWest=$southWest, " +
            "northEast=$northEast" +
            ")"

    public companion object {
        public const val INVALID_SLOT: Int = -1
    }
}

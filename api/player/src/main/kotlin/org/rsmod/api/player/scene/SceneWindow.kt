package org.rsmod.api.player.scene

import org.rsmod.api.repo.region.RegionStaticTemplate
import org.rsmod.game.region.Region
import org.rsmod.game.region.util.RegionRotations
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.game.region.zone.RegionZoneFlag
import org.rsmod.game.scene.SceneBuildArea
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/** A rectangle of map zones, copied to [destX], [destZ] within the scene region. */
public data class SceneBlock(
    public val sourceX: Int,
    public val sourceZ: Int,
    public val zoneWidth: Int,
    public val zoneLength: Int,
    public val destX: Int,
    public val destZ: Int,
    public val rotation: Int = 0,
    public val sourceLevel: Int = 0,
    public val destLevel: Int = sourceLevel,
)

/** The region zone the client's build area is centred on while a [SceneWindow] is shown. */
public data class SceneView(public val centerX: Int, public val centerZ: Int)

/**
 * One copied stretch of map that a cutscene can show by itself. Windows packed into the same region
 * need their own [flag], so that a map tile shown by several of them resolves to the right copy.
 */
public class SceneWindow(
    public val flag: RegionZoneFlag,
    public val blocks: List<SceneBlock>,
) {
    /** The copied zones by their position, in zones, within the scene region. */
    public val zones: Map<ZoneKey, RegionZoneCopy> = buildMap {
        for (block in blocks) {
            for (x in 0 until block.zoneWidth) {
                for (z in 0 until block.zoneLength) {
                    val (destX, destZ) =
                        RegionRotations.translateZone(
                            regionRot = block.rotation,
                            zoneX = x,
                            zoneZ = z,
                            zoneWidth = block.zoneWidth,
                            zoneLength = block.zoneLength,
                        )
                    val dest = ZoneKey(block.destX + destX, block.destZ + destZ, block.destLevel)
                    val source = ZoneKey(block.sourceX + x, block.sourceZ + z, block.sourceLevel)
                    val previous = put(dest, RegionZoneCopy(source, block.rotation, flag))
                    require(previous == null) { "Scene blocks overlap: zone=$dest, blocks=$blocks" }
                }
            }
        }
    }

    /** Where the map tile [source] ended up in [region], following its zone's rotation. */
    public fun toRegion(region: Region, source: CoordGrid): CoordGrid = region.normal[source, flag]

    public fun buildArea(region: Region, view: SceneView, reload: Boolean): SceneBuildArea {
        val regionZone = region.southWestZone
        val center = regionZone.translate(view.centerX, view.centerZ)
        return SceneBuildArea(
            base = center.translate(-BUILD_AREA_ZONE_RADIUS, -BUILD_AREA_ZONE_RADIUS).toCoords(),
            center = center,
            reload = reload,
            zones = zones.mapKeys { (zone, _) -> zone.translate(regionZone.x, regionZone.z) },
        )
    }

    internal fun copyInto(template: RegionStaticTemplate) {
        for ((zone, copy) in zones) {
            template[zone.x, zone.z, zone.level] = copy
        }
    }

    private companion object {
        const val BUILD_AREA_ZONE_RADIUS = 6
    }
}

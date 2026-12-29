package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import dev.openrune.types.ObjectServerType
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohHotspotRow
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.loc.LocLayerConstants

/** Works out the locs a piece of furniture consists of on the markers of its hotspot. */
internal object PohFurnitureParts {
    private val FLOOR_CAGES =
        setOf(
            "loc.poh_cage_throneroom",
            "loc.poh_magic_cage_lesser",
            "loc.poh_magic_cage_greater",
        )

    fun of(
        player: Player,
        key: String,
        furniture: FurnitureRow,
        markers: List<LocInfo>,
    ): List<LocInfo> {
        val multiTile = PohDefinitions.getMultiTileDef(furniture)
        if (multiTile != null) {
            if (multiTile.tiles.all { it.tile != null }) return mosaicOf(multiTile, markers)
            val builtByMarker = multiTile.tiles.associate { it.markerLocId to it.builtLocId }
            return markers.mapNotNull { marker ->
                builtByMarker[marker.id]?.let { marker.becoming(it) }
            }
        }
        val built = PohBuiltLocs.resolve(player, key, furniture) ?: return emptyList()
        return partsOf(built, markers)
    }

    /** Whether markers [furniture] leaves uncovered are in its way, not room for the next tier. */
    fun hidesSpareMarkers(hotspot: PohHotspotRow, furniture: FurnitureRow): Boolean {
        val spreads = PohDefinitions.getMultiTileDef(furniture) != null
        val cage = PohDefinitions.resolveBuiltLoc(furniture)?.internalName in FLOOR_CAGES
        val upgradable =
            hotspot.builddata.any {
                PohDefinitions.upgradeSource(hotspot, it)?.rowId == furniture.rowId
            }
        return (spreads || cage || PohStairs.isStairs(furniture)) && !upgradable
    }

    /** Lays out parts that each belong on one particular tile, whichever way the room is turned. */
    private fun mosaicOf(multiTile: MultiTileDef, markers: List<LocInfo>): List<LocInfo> {
        val turned = markers.minByOrNull { it.id }?.angle ?: return emptyList()
        val fromNorthWest =
            markers.sortedWith(
                compareBy(
                    { -it.coords.templateZ(turned) },
                    { it.coords.templateX(turned) },
                )
            )
        return multiTile.tiles
            .sortedBy { it.tile }
            .zip(fromNorthWest) { part, marker ->
                marker.becoming(part.builtLocId).reshaped(marker.shape, turned)
            }
    }

    private fun CoordGrid.templateX(turned: LocAngle): Int =
        when (turned) {
            LocAngle.West -> x
            LocAngle.North -> -z
            LocAngle.East -> -x
            LocAngle.South -> z
        }

    private fun CoordGrid.templateZ(turned: LocAngle): Int =
        when (turned) {
            LocAngle.West -> z
            LocAngle.North -> x
            LocAngle.East -> -z
            LocAngle.South -> -x
        }

    private fun partsOf(built: ObjectServerType, markers: List<LocInfo>): List<LocInfo> {
        val stairs = markers.filter { "stairs" in it.markerName && "stairs" in built.internalName }
        val candidates = stairs.ifEmpty { markers }
        val anchor = candidates.minOfOrNull { it.id } ?: return emptyList()
        val parts = candidates.filter { it.id == anchor }.map { it.becoming(built.id) }
        if (built.internalName !in FLOOR_CAGES) return parts
        val cage = parts.map { it.reshaped(LocShape.CentrepieceStraight, it.turnAngle(2)) }
        if (built.width == 1) return cage
        val corner = cage.minBy { it.coords.x + it.coords.z }
        return listOf(corner.reshaped(LocShape.CentrepieceStraight, LocAngle.West))
    }

    private val LocInfo.markerName: String
        get() = ServerCacheManager.getObject(id)?.internalName.orEmpty()

    private fun LocInfo.becoming(locId: Int): LocInfo = copy(entity = entity.copy(id = locId))

    private fun LocInfo.reshaped(shape: LocShape, angle: LocAngle): LocInfo =
        copy(
            layer = LocLayerConstants.of(shape.id),
            entity = entity.copy(shape = shape.id, angle = angle.id),
        )
}

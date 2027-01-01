package org.rsmod.content.skills.construction

import dev.openrune.types.ObjectServerType
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.enums.PohFurnitureEnums
import org.rsmod.api.enums.PohStairEnums
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohHotspotRow
import org.rsmod.api.table.PohRoomRow
import org.rsmod.api.table.construction.ConstructionMultiTileRow
import org.rsmod.content.skills.construction.rooms.Trophies

data class TileSwap(
    val markerLocId: Int,
    val builtLocId: Int,
    val tile: Int?,
)

/** The parts of furniture that covers more than one marker. */
class MultiTileDef(val tiles: List<TileSwap>)

private const val SOUTH = 2

/** The table's default for `has_roof` is 1, which an unset column does not report. */
internal val PohRoomRow.isIndoor: Boolean
    get() = hasRoof != 0

/** The table's default for `door_locations` is the south side alone. */
internal val PohRoomRow.doorSides: List<Int>
    get() = doorLocations.ifEmpty { listOf(SOUTH) }

object PohDefinitions {

    const val GARDEN_ROOM_TYPE = 2
    const val FORMAL_GARDEN_ROOM_TYPE = 21
    const val DUNGEON_STAIRS_ROOM_TYPE = 19
    const val SKILL_HALL_ROOM_TYPE = 7
    const val COSTUME_ROOM_TYPE = 23
    const val QUEST_HALL_ROOM_TYPE = 9
    const val MENAGERIE_INDOOR_ROOM_TYPE = 24
    const val MENAGERIE_OUTDOOR_ROOM_TYPE = 25
    const val ACHIEVEMENT_GALLERY_ROOM_TYPE = 27

    val MENAGERIE_ROOM_TYPES = setOf(MENAGERIE_INDOOR_ROOM_TYPE, MENAGERIE_OUTDOOR_ROOM_TYPE)

    val rooms: List<PohRoomRow> = PohRoomRow.all()
    val hotspots: List<PohHotspotRow> = PohHotspotRow.all()

    val roomsByRoomType: Map<Int, PohRoomRow> = rooms.associateBy { it.roomType }

    /** Halls by their room type, with the variant that has a hole in its floor for stairs. */
    private val stairVariants: Map<Int, PohRoomRow> =
        PohStairEnums.poh_stair_variants.backing.entries.associate { (hall, variant) ->
            PohRoomRow.getRow(hall.id).roomType to PohRoomRow.getRow(checkNotNull(variant).id)
        }

    private val builtLocs: Map<Int, ObjectServerType?> =
        PohFurnitureEnums.poh_furniture_locs.backing.mapKeys { it.key.id }

    private val buildXp: Map<Int, Int?> =
        PohFurnitureEnums.poh_furniture_xp.backing.mapKeys { it.key.id }

    private val multiTiles: Map<Int, MultiTileDef> =
        ConstructionMultiTileRow.all()
            .groupBy({ it.furnitureObj.id }, { TileSwap(it.marker.id, it.built.id, it.tile) })
            .mapValues { MultiTileDef(it.value) }

    /** The hotspot of its room each marker loc stands for. */
    val hotspotMarkers: Map<Int, Int> =
        PohEnums.poh_hotspot_markers.backing.entries.associate { (marker, hotspot) ->
            marker.id to checkNotNull(hotspot)
        }

    fun hotspotFurniture(hotspot: PohHotspotRow): List<FurnitureRow> {
        return hotspot.builddata
    }

    /** What has to stand in [hotspot] before [furniture] can be built there, if anything. */
    fun upgradeSource(hotspot: PohHotspotRow, furniture: FurnitureRow): FurnitureRow? {
        // The mahogany swordfish names the harpoonfish here, so Trophies.upgradeOf decides instead.
        if (Trophies.isUpgrade(furniture)) return null
        val options = hotspot.builddata
        val relative = furniture.upgradeSourceRelative
        val source =
            if (relative != null) {
                options.indexOfFirst { it.rowId == furniture.rowId } - relative
            } else {
                (furniture.upgradeSourceAbsolute ?: return null) - 1
            }
        return options.getOrNull(source)
    }

    fun buildXp(furniture: FurnitureRow): Int? = buildXp[furniture.rowId]

    fun getMultiTileDef(furniture: FurnitureRow): MultiTileDef? = multiTiles[furniture.modelObj.id]

    /** The single loc [furniture] is built as, or null when it is made of several parts. */
    fun resolveBuiltLoc(furniture: FurnitureRow): ObjectServerType? = builtLocs[furniture.rowId]

    fun isBuildable(furniture: FurnitureRow): Boolean =
        getMultiTileDef(furniture) != null || resolveBuiltLoc(furniture) != null

    fun stairDownVariant(roomType: Int): PohRoomRow? =
        stairVariants[roomType] ?: stairVariants.values.firstOrNull { it.roomType == roomType }

    fun stairBaseVariant(roomType: Int): PohRoomRow? =
        stairVariants.entries.firstOrNull { it.value.roomType == roomType }?.key?.let(roomsByRoomType::get)
}

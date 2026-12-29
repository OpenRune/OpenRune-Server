package org.rsmod.content.skills.construction

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohHotspotRow
import org.rsmod.api.table.PohRoomRow
import org.rsmod.api.table.construction.ConstructionFurnitureXpRow
import org.rsmod.api.table.construction.ConstructionLocOverrideRow
import org.rsmod.content.skills.construction.rooms.PohLocResolver

data class TileSwap(
    val markerLocId: Int,
    val builtLocId: Int,
)

data class MultiTileDef(
    val furnitureObj: String,
    val tiles: List<TileSwap>,
)

object PohDefinitions {

    const val GARDEN_ROOM_TYPE = 2
    const val FORMAL_GARDEN_ROOM_TYPE = 21
    const val DUNGEON_STAIRS_ROOM_TYPE = 19

    private val logger = InlineLogger()

    private val BUILT_FURNITURE_CATEGORY: Int by lazy {
        "category.poh_built_furniture".asRSCM(RSCMType.CATEGORY)
    }

    val rooms: List<PohRoomRow> = PohRoomRow.all()
    val hotspots: List<PohHotspotRow> = PohHotspotRow.all()

    val roomsByRowId: Map<Int, PohRoomRow> by lazy {
        rooms.associateBy { it.rowId }
    }

    val roomsByRoomType: Map<Int, PohRoomRow> by lazy {
        rooms.associateBy { it.roomType }
    }

    fun warmIndexes() {
        builtLocIndexes.byName
        for (row in FurnitureRow.all()) {
            resolveBuiltLoc(row)
        }
    }

    fun hotspotFurniture(hotspot: PohHotspotRow): List<FurnitureRow> {
        return hotspot.builddata
    }

    /** What has to stand in [hotspot] before [furniture] can be built there, if anything. */
    fun upgradeSource(hotspot: PohHotspotRow, furniture: FurnitureRow): FurnitureRow? {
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

    private val furnitureXpByRow: Map<Int, Int> by lazy {
        ConstructionFurnitureXpRow.all().associate { it.furniture.rowId to it.xp }
    }

    fun buildXp(furniture: FurnitureRow): Int? = furnitureXpByRow[furniture.rowId]

    private var multiTileDefs: Map<String, MultiTileDef> = emptyMap()

    fun loadMultiTileDefs(defs: List<MultiTileDef>) {
        multiTileDefs = defs.associateBy { it.furnitureObj }
    }

    fun getMultiTileDef(furniture: FurnitureRow): MultiTileDef? {
        val objName = furniture.modelObj.internalName.removePrefix("obj.")
        return multiTileDefs[objName]
    }

    fun rugVariant(furniture: FurnitureRow): Int? {
        val name = furniture.modelObj.internalName.removePrefix("obj.")
        val match = Regex("^poh_rug_(\\d+)$").find(name) ?: return null
        val variant = match.groupValues[1].toIntOrNull() ?: return null
        return if (PohLocResolver.resolveLocId("loc.poh_rugmiddle$variant") != null) variant else null
    }

    fun isRug(furniture: FurnitureRow): Boolean =
        furniture.modelObj.internalName.removePrefix("obj.").startsWith("poh_rug_")

    fun rugPartLocIds(variant: Int): Set<Int> =
        listOfNotNull(
            PohLocResolver.resolveLocId("loc.poh_rugmiddle$variant"),
            PohLocResolver.resolveLocId("loc.poh_rugside$variant"),
            PohLocResolver.resolveLocId("loc.poh_rugcorner$variant"),
        ).toSet()

    fun rugPartLocId(markerInternalName: String, variant: Int): Int? {
        val part = when {
            markerInternalName.endsWith("_middle") -> "middle"
            markerInternalName.endsWith("_side") -> "side"
            markerInternalName.endsWith("_corner") -> "corner"
            else -> return null
        }
        return PohLocResolver.resolveLocId("loc.poh_rug$part$variant")
    }

    fun isStraightStaircase(furniture: FurnitureRow): Boolean =
        furniture.modelObj.internalName.removePrefix("obj.").startsWith("poh_stairs_")

    fun isStairDownRoom(roomType: Int): Boolean {
        val obj = roomsByRoomType[roomType]?.roomObj?.internalName ?: return false
        if (!obj.endsWith("a")) return false
        return rooms.any { it.roomObj.internalName == obj.dropLast(1) }
    }

    fun stairDownVariant(roomType: Int): PohRoomRow? {
        val obj = roomsByRoomType[roomType]?.roomObj?.internalName ?: return null
        val aName = if (obj.endsWith("a")) obj else "${obj}a"
        return rooms.firstOrNull { it.roomObj.internalName == aName }
    }

    fun stairBaseVariant(roomType: Int): PohRoomRow? {
        val obj = roomsByRoomType[roomType]?.roomObj?.internalName ?: return null
        if (!obj.endsWith("a")) return null
        val baseName = obj.dropLast(1)
        return rooms.firstOrNull { it.roomObj.internalName == baseName }
    }

    fun stairDownLoc(furniture: FurnitureRow): ObjectServerType? {
        val base = furniture.modelObj.internalName.removePrefix("obj.")
        val objId = runCatching {
            ServerCacheManager.getItem("obj.${base}_down".asRSCM(RSCMType.OBJ))?.id
        }.getOrNull() ?: return null
        return locOverrideByObjId[objId]
    }

    fun stairDownRowId(furniture: FurnitureRow): Int? {
        val name = runCatching {
            RSCM.getReverseMapping(RSCMType.DBROW, furniture.rowId)
        }.getOrNull()?.removePrefix("dbrow.") ?: return null
        return runCatching { FurnitureRow.getRow("dbrow.${name}_down").rowId }.getOrNull()
    }

    fun isMultiTile(furniture: FurnitureRow): Boolean {
        return getMultiTileDef(furniture) != null
    }

    private val resolvedLocCache = HashMap<Int, ObjectServerType?>()

    private val locOverrideByObjId: Map<Int, ObjectServerType> by lazy {
        ConstructionLocOverrideRow.all().associate { it.furnitureObj.id to it.builtLoc }
    }

    private val digitUnderscoreRegex = Regex("_(\\d)")

    private data class BuiltLocIndexes(
        val byName: Map<String, ObjectServerType>,
        val byDisplayName: Map<String, ObjectServerType>,
    )

    private val builtLocIndexes: BuiltLocIndexes by lazy {
        val byName = LinkedHashMap<String, ObjectServerType>()
        val byDisplayName = HashMap<String, ObjectServerType>()
        for (loc in ServerCacheManager.getObjects().values) {
            if (loc.category != BUILT_FURNITURE_CATEGORY) continue
            val name = loc.internalName.removePrefix("loc.")
            byName[name] = loc
            val noUnderscore = name.replace(digitUnderscoreRegex, "$1")
            if (noUnderscore != name) byName[noUnderscore] = loc
            byDisplayName.putIfAbsent(loc.name, loc)
        }
        BuiltLocIndexes(byName, byDisplayName)
    }

    private val builtLocIndex: Map<String, ObjectServerType>
        get() = builtLocIndexes.byName

    fun resolveBuiltLoc(furniture: FurnitureRow): ObjectServerType? {
        return resolvedLocCache.getOrPut(furniture.rowId) {
            val baseName = furniture.modelObj.internalName.removePrefix("obj.")
            val furnitureName = runCatching {
                RSCM.getReverseMapping(RSCMType.DBROW, furniture.rowId)
            }.getOrNull()?.removePrefix("dbrow.")
            if (furnitureName != null && (furnitureName.endsWith("_down") || furnitureName.endsWith("_up"))) {
                val variantObjId = runCatching {
                    ServerCacheManager.getItem("obj.$furnitureName".asRSCM(RSCMType.OBJ))?.id
                }.getOrNull()
                if (variantObjId != null) {
                    locOverrideByObjId[variantObjId]?.let { return@getOrPut it }
                }
            }

            locOverrideByObjId[furniture.modelObj.id]
                ?: PohLocResolver.resolveLocType("loc.$baseName")
                ?: builtLocIndex[baseName.replace(Regex("_(\\d+)$"), "$1")]
                ?: PohLocResolver.resolveLocType("loc.${baseName.replace("plant", "plantb")}")
                ?: builtLocIndex[collapseUnderscores(baseName)]
                ?: findByDisplayName(furniture.modelObj.name)
        }
    }

    private fun collapseUnderscores(name: String): String {

        val match = Regex("^(poh_)(.+?)(_\\d+)?$").find(name) ?: return name
        val prefix = match.groupValues[1]
        val middle = match.groupValues[2].replace("_", "")
        val suffix = match.groupValues[3]
        return "$prefix$middle$suffix".replace(Regex("_(\\d+)$"), "$1")
    }

    private fun findByDisplayName(displayName: String): ObjectServerType? {
        if (displayName.isBlank()) return null
        return builtLocIndexes.byDisplayName[displayName]
    }
}

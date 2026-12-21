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

    private val locByName: Map<String, ObjectServerType>
        get() = PohLocResolver.typesByInternalName

    fun warmIndexes() {
        PohLocResolver.typesByInternalName
        builtLocIndexes.byName
        for (row in FurnitureRow.all()) {
            resolveBuiltLoc(row)
        }
    }

    fun hotspotFurniture(hotspot: PohHotspotRow): List<FurnitureRow> {
        return hotspot.builddata
    }

    private val furnitureXpByName: Map<String, Int> by lazy {
        ConstructionFurnitureXpRow.all().associate { it.name to it.xp }
    }

    fun buildXp(furniture: FurnitureRow): Int? = furnitureXpByName[furniture.name]

    // Multi-tile definitions keyed by furniture obj name (e.g. "poh_rug_1")
    private var multiTileDefs: Map<String, MultiTileDef> = emptyMap()

    fun loadMultiTileDefs(defs: List<MultiTileDef>) {
        multiTileDefs = defs.associateBy { it.furnitureObj }
        logger.info { "POH: loaded ${defs.size} multi-tile furniture definitions" }
    }

    fun getMultiTileDef(furniture: FurnitureRow): MultiTileDef? {
        val objName = furniture.modelObj.internalName.removePrefix("obj.")
        return multiTileDefs[objName]
    }

    fun rugVariant(furniture: FurnitureRow): Int? {
        val name = furniture.modelObj.internalName.removePrefix("obj.")
        val match = Regex("^poh_rug_(\\d+)$").find(name) ?: return null
        val variant = match.groupValues[1].toIntOrNull() ?: return null
        return if (locByName.containsKey("loc.poh_rugmiddle$variant")) variant else null
    }

    fun isRug(furniture: FurnitureRow): Boolean =
        furniture.modelObj.internalName.removePrefix("obj.").startsWith("poh_rug_")

    fun rugPartLocIds(variant: Int): Set<Int> =
        listOfNotNull(
            locByName["loc.poh_rugmiddle$variant"]?.id,
            locByName["loc.poh_rugside$variant"]?.id,
            locByName["loc.poh_rugcorner$variant"]?.id,
        ).toSet()

    fun rugPartLocId(markerInternalName: String, variant: Int): Int? {
        val part = when {
            markerInternalName.endsWith("_middle") -> "middle"
            markerInternalName.endsWith("_side") -> "side"
            markerInternalName.endsWith("_corner") -> "corner"
            else -> return null
        }
        return locByName["loc.poh_rug$part$variant"]?.id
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
                ?: locByName["loc.$baseName"]
                ?: builtLocIndex[baseName.replace(Regex("_(\\d+)$"), "$1")]
                ?: locByName["loc.${baseName.replace("plant", "plantb")}"]
                ?: builtLocIndex[collapseUnderscores(baseName)]
                ?: findByDisplayName(furniture.modelObj.name)
        }
    }

    private fun collapseUnderscores(name: String): String {
        // Keep poh_ prefix and trailing _N, collapse middle underscores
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

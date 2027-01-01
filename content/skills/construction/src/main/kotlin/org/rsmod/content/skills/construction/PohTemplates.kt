package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.table.PohRoomRow
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.region.util.RegionRotations
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.util.Rotations

/** Reads a room's template and places its locs in a house cell the way the region would. */
class PohTemplates @Inject constructor(private val locRepo: LocRepository) {
    fun locsIn(room: PohRoomRow, styleId: Int, cell: ZoneKey, rotation: Int): List<LocInfo> {
        if (room.sourceOffset.size < 2) return emptyList()
        val (baseZoneX, level) = PohInstance.styleZoneInfo(styleId)
        val source =
            ZoneKey(
                baseZoneX + room.sourceOffset[0] / ZoneGrid.LENGTH,
                PohInstance.POH_TEMPLATE_BASE_ZONE_Z + room.sourceOffset[1] / ZoneGrid.LENGTH,
                level,
            )
        val base = cell.toCoords()
        return locRepo.findAll(source).toList().mapNotNull { loc ->
            val type = ServerCacheManager.getObject(loc.id) ?: return@mapNotNull null
            val width = Rotations.rotate(loc.angleId, type.width, type.length)
            val length = Rotations.rotate(loc.angleId, type.length, type.width)
            val offset =
                RegionRotations.translateLoc(rotation, ZoneGrid.from(loc.coords), width, length)
            val coords = base.translate(offset)
            if (ZoneKey.from(coords) != cell) return@mapNotNull null
            val angle = (loc.angleId + rotation) and 3
            loc.copy(coords = coords, entity = loc.entity.copy(angle = angle))
        }
    }
}

package org.rsmod.content.skills.construction.rooms

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.table.FurnitureRow
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohBuildingMode
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohTemplates
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.loc.LocLayerConstants

enum class ThroneTrap {
    SteelCage,
    Trapdoor,
    LesserMagicCage,
    GreaterMagicCage,
}

class ThroneFloor(
    val host: Player,
    val session: HouseSession,
    val room: PohInstance.PlacedRoom,
    val trap: ThroneTrap?,
    private val cage: Int?,
    val tiles: List<LocInfo>,
) {
    val cageCorner: LocInfo = tiles.minBy { it.coords.x + it.coords.z }

    val cageParts: List<LocInfo> = partsOfCage()

    val pit: List<LocInfo> =
        tiles.map { it.becoming(PIT.asRSCM(RSCMType.LOC), it.angle, LocShape.GroundDecor) }

    fun contains(coords: CoordGrid): Boolean = tiles.any { it.coords == coords }

    private fun partsOfCage(): List<LocInfo> {
        if (cage == null) return emptyList()
        val around = tiles.takeLast(1) + tiles.dropLast(1)
        if (trap == ThroneTrap.SteelCage) {
            return around.flatMap {
                listOf(it.becoming(cage, it.turnAngle(2), LocShape.CentrepieceStraight), wallAt(it))
            }
        }
        val angle = LocAngle[room.rotation]
        return listOf(cageCorner.becoming(cage, angle, LocShape.CentrepieceStraight)) +
            around.map(::wallAt)
    }

    private fun wallAt(tile: LocInfo): LocInfo =
        tile.becoming(CAGE_WALL.asRSCM(RSCMType.LOC), tile.angle, LocShape.WallL)

    private fun LocInfo.becoming(loc: Int, angle: LocAngle, shape: LocShape): LocInfo =
        copy(
            layer = LocLayerConstants.of(shape.id),
            entity = LocEntity(loc, shape.id, angle.id),
        )

    private companion object {
        const val CAGE_WALL = "loc.poh_inviswall_active"
        const val PIT = "loc.deserttreasure_pitfall"
    }
}

class ThroneFloors
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val templates: PohTemplates,
    private val locRepo: LocRepository,
    private val playerList: PlayerList,
) {
    fun find(player: Player, coords: CoordGrid): ThroneFloor? {
        val session = pohInstance.sessionOf(player) ?: return null
        val host = pohInstance.hostOf(player) ?: return null
        val room = pohInstance.roomAt(host, coords) ?: return null
        val tiles =
            templates
                .locsIn(room.row, pohInstance.houseStyle(host), room.zone, room.rotation)
                .filter { PohDefinitions.hotspotMarkers[it.id] == FLOOR_HOTSPOT }
                .sortedBy { (it.angleId - room.rotation + 1) and 3 }
        if (tiles.isEmpty()) return null
        val built = PohBuildingMode.getSavedFurniture(host)[room.furnitureKey(FLOOR_HOTSPOT)]
        val furniture = built?.let { FurnitureRow.getRow(it) }
        val cage = furniture?.let { CAGES[it.modelObj.id] }
        return ThroneFloor(host, session, room, furniture?.let(::trapOf), cage, tiles)
    }

    private fun trapOf(floor: FurnitureRow): ThroneTrap? =
        when (floor.modelObjGameval) {
            "obj.poh_throne_room_cage_2" -> ThroneTrap.SteelCage
            "obj.poh_throne_room_cage_3" -> ThroneTrap.Trapdoor
            "obj.poh_throne_room_cage_4" -> ThroneTrap.LesserMagicCage
            "obj.poh_throne_room_cage_5" -> ThroneTrap.GreaterMagicCage
            else -> null
        }

    fun hasCageStanding(floor: ThroneFloor): Boolean = floor.cageParts.any(::isStanding)

    fun isUndecided(floor: ThroneFloor): Boolean =
        floor.cageCorner.coords in floor.session.undecidedCages

    fun settle(floor: ThroneFloor) {
        floor.session.undecidedCages -= floor.cageCorner.coords
    }

    fun closeCage(floor: ThroneFloor, afterFirstPart: () -> Unit = {}) {
        floor.session.undecidedCages += floor.cageCorner.coords
        for ((index, part) in floor.cageParts.withIndex()) {
            locRepo.add(part, Int.MAX_VALUE)
            if (index == 0) afterFirstPart()
        }
    }

    fun openCage(floor: ThroneFloor) {
        settle(floor)
        for (part in floor.cageParts) locRepo.del(part, Int.MAX_VALUE)
    }

    fun openPit(floor: ThroneFloor): Boolean {
        if (floor.pit.any(::isStanding)) return false
        for (part in floor.pit) {
            val cover = locRepo.findAll(part.coords).firstOrNull { it.layer == part.layer }
            locRepo.add(part, PIT_TICKS) {
                if (cover != null) locRepo.add(cover, Int.MAX_VALUE)
            }
        }
        return true
    }

    fun hasOubliette(floor: ThroneFloor): Boolean {
        val room = floor.room
        val below = PohInstance.getRoom(floor.host, room.cellX, room.cellZ, room.level - 1)
        return below != 0 && below shr 2 == PohDefinitions.OUBLIETTE_ROOM_TYPE
    }

    fun oublietteFloor(player: Player): FurnitureRow? {
        val host = pohInstance.hostOf(player) ?: return null
        val room = pohInstance.roomAt(host, player.coords) ?: return null
        if (room.row.roomType != PohDefinitions.OUBLIETTE_ROOM_TYPE) return null
        val built = PohBuildingMode.getSavedFurniture(host)[room.furnitureKey(0)] ?: return null
        return FurnitureRow.getRow(built)
    }

    fun isInPool(player: Player): Boolean =
        oublietteFloor(player)?.modelObjGameval == "obj.poh_oubliette_pool"

    fun tileUnder(floor: ThroneFloor, player: Player): LocInfo? =
        floor.tiles.firstOrNull { it.coords == player.coords }

    fun trapped(floor: ThroneFloor): List<Player> =
        floor.session.occupants
            .mapNotNull { it.resolve(playerList) }
            .filter { floor.contains(it.coords) }

    private fun isStanding(part: LocInfo): Boolean =
        locRepo.findAll(part.coords).any { it.id == part.id && it.shapeId == part.shapeId }

    companion object {
        private const val FLOOR_HOTSPOT = 1
        private const val PIT_TICKS = 8

        private val CAGES =
            PohEnums.poh_throne_cages.filterValuesNotNull().associate { (floor, cage) ->
                floor.id to cage.id
            }

        fun isCage(loc: Int): Boolean = loc in CAGES.values
    }
}

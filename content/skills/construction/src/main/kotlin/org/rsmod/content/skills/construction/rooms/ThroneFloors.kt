package org.rsmod.content.skills.construction.rooms

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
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

/** What the lever of a throne room works. Until it is pulled they all look like a plain floor. */
enum class ThroneTrap(val cage: String?) {
    SteelCage("loc.poh_cage_throneroom"),
    Trapdoor(null),
    LesserMagicCage("loc.poh_magic_cage_lesser"),
    GreaterMagicCage("loc.poh_magic_cage_greater");

    companion object {
        private val CAGES =
            entries.mapNotNullTo(HashSet()) { trap -> trap.cage?.asRSCM(RSCMType.LOC) }

        fun isCage(loc: Int): Boolean = loc in CAGES
    }
}

/** The four tiles in front of a throne. [tiles] are turned the way the floor on them is. */
class ThroneFloor(
    val host: Player,
    val session: HouseSession,
    val room: PohInstance.PlacedRoom,
    val trap: ThroneTrap?,
    val tiles: List<LocInfo>,
) {
    /** The tile a magic cage is placed on, from where it covers all four. */
    val cageCorner: LocInfo = tiles.minBy { it.coords.x + it.coords.z }

    /** The locs of the closed cage together with the walls that keep people in. */
    val cageParts: List<LocInfo> =
        cage() + tiles.map { it.becoming(CAGE_WALL, it.angle, LocShape.WallL) }

    val pit: List<LocInfo> = tiles.map { it.becoming(PIT, it.angle, LocShape.GroundDecor) }

    fun contains(coords: CoordGrid): Boolean = tiles.any { it.coords == coords }

    private fun cage(): List<LocInfo> {
        val cage = trap?.cage ?: return emptyList()
        if (trap == ThroneTrap.SteelCage) {
            return tiles.map { it.becoming(cage, it.turnAngle(2), LocShape.CentrepieceStraight) }
        }
        val angle = LocAngle[room.rotation]
        return listOf(cageCorner.becoming(cage, angle, LocShape.CentrepieceStraight))
    }

    private fun LocInfo.becoming(loc: String, angle: LocAngle, shape: LocShape): LocInfo =
        copy(
            layer = LocLayerConstants.of(shape.id),
            entity = LocEntity(loc.asRSCM(RSCMType.LOC), shape.id, angle.id),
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
    /** The floor of the throne room [coords] is in, in the house [player] is in. */
    fun find(player: Player, coords: CoordGrid): ThroneFloor? {
        val session = pohInstance.sessionOf(player) ?: return null
        val host = pohInstance.hostOf(player) ?: return null
        val room = pohInstance.roomAt(host, coords) ?: return null
        val tiles =
            templates
                .locsIn(room.row, pohInstance.houseStyle(host), room.zone, room.rotation)
                .filter { PohDefinitions.hotspotMarkers[it.id] == FLOOR_HOTSPOT }
        if (tiles.isEmpty()) return null
        val built = PohBuildingMode.getSavedFurniture(host)[room.furnitureKey(FLOOR_HOTSPOT)]
        val trap = built?.let { trapOf(FurnitureRow.getRow(it)) }
        return ThroneFloor(host, session, room, trap, tiles)
    }

    private fun trapOf(floor: FurnitureRow): ThroneTrap? =
        when (floor.modelObjGameval) {
            "obj.poh_throne_room_cage_2" -> ThroneTrap.SteelCage
            "obj.poh_throne_room_cage_3" -> ThroneTrap.Trapdoor
            "obj.poh_throne_room_cage_4" -> ThroneTrap.LesserMagicCage
            "obj.poh_throne_room_cage_5" -> ThroneTrap.GreaterMagicCage
            else -> null
        }

    fun isCaged(floor: ThroneFloor): Boolean =
        floor.trap?.cage != null && floor.cageParts.any(::isStanding)

    fun closeCage(floor: ThroneFloor) {
        for (part in floor.cageParts) locRepo.add(part, Int.MAX_VALUE)
    }

    fun openCage(floor: ThroneFloor) {
        for (part in floor.cageParts) locRepo.del(part, Int.MAX_VALUE)
    }

    fun openPit(floor: ThroneFloor) {
        if (floor.pit.any(::isStanding)) return
        for (part in floor.pit) {
            val cover = locRepo.findAll(part.coords).firstOrNull { it.layer == part.layer }
            locRepo.add(part, PIT_TICKS) {
                if (cover != null) locRepo.add(cover, Int.MAX_VALUE)
            }
        }
    }

    fun hasOubliette(floor: ThroneFloor): Boolean {
        val room = floor.room
        val below = PohInstance.getRoom(floor.host, room.cellX, room.cellZ, room.level - 1)
        return below != 0 && below shr 2 == PohDefinitions.OUBLIETTE_ROOM_TYPE
    }

    fun trapped(floor: ThroneFloor): List<Player> =
        floor.session.occupants
            .mapNotNull { it.resolve(playerList) }
            .filter { floor.contains(it.coords) }

    private fun isStanding(part: LocInfo): Boolean =
        locRepo.findAll(part.coords).any { it.id == part.id && it.shapeId == part.shapeId }

    private companion object {
        const val FLOOR_HOTSPOT = 1
        const val PIT_TICKS = 7
    }
}

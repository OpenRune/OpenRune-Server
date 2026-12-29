package org.rsmod.content.skills.construction

import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohRoomRow
import org.rsmod.content.skills.construction.PohInstance.Companion.getRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.setRoomGrid
import org.rsmod.game.entity.Player

/**
 * Which rooms above each other are joined. Halls and dungeon stairs join when they face the same
 * way and hold both ends of one staircase. A garden joins the stairs below its dungeon entrance.
 */
internal object PohStairs {
    private const val HOTSPOT = 0

    private val STRAIGHT =
        listOf(
            "dbrow.poh_stairs_oak" to "dbrow.poh_stairs_oak_down",
            "dbrow.poh_stairs_teak" to "dbrow.poh_stairs_teak_down",
            "dbrow.poh_stairs_marble" to "dbrow.poh_stairs_marble_down",
        )
    private val SPIRAL =
        listOf("dbrow.poh_spiralstairs_limestone", "dbrow.poh_spiralstairs_marble")

    private val entrance: FurnitureRow by lazy {
        FurnitureRow.getRow("dbrow.poh_garden_centrepiece_5")
    }
    private val ends: List<Pair<FurnitureRow, FurnitureRow>> by lazy {
        (STRAIGHT + SPIRAL.map { it to it })
            .map { (up, down) -> FurnitureRow.getRow(up) to FurnitureRow.getRow(down) }
    }
    private val endAbove: Map<Int, FurnitureRow> by lazy {
        ends.associate { (up, down) -> up.rowId to down }
    }
    private val endBelow: Map<Int, FurnitureRow> by lazy {
        ends.associate { (up, down) -> down.rowId to up }
    }

    fun isStairs(furniture: FurnitureRow): Boolean =
        furniture.rowId in endAbove || furniture.rowId in endBelow

    fun isSpiral(furniture: FurnitureRow): Boolean =
        endAbove[furniture.rowId]?.rowId == furniture.rowId

    fun downEndOf(stairs: FurnitureRow): FurnitureRow = endAbove.getValue(stairs.rowId)

    /** The row the build menu lists for [rowId], which knows only the ends that lead up. */
    fun menuRowOf(rowId: Int): Int = endBelow[rowId]?.rowId ?: rowId

    fun standing(player: Player, level: Int, cellX: Int, cellZ: Int): Int? =
        PohBuildingMode.getSavedFurniture(player)[
            PohBuildingMode.furnitureKey(level, cellX, cellZ, HOTSPOT),
        ]

    /** Puts [end] up. Only a hall whose stairs lead down has the variant with a hole in its floor. */
    fun place(player: Player, level: Int, cellX: Int, cellZ: Int, end: FurnitureRow) {
        val leadsDown = end.rowId in endBelow && !isSpiral(end)
        setFloor(player, level, cellX, cellZ, open = leadsDown)
        PohBuildingMode.saveFurniture(player, level, cellX, cellZ, HOTSPOT, end.rowId)
    }

    fun remove(player: Player, level: Int, cellX: Int, cellZ: Int) {
        setFloor(player, level, cellX, cellZ, open = false)
        PohBuildingMode.removeFurniture(player, level, cellX, cellZ, HOTSPOT)
    }

    private fun setFloor(player: Player, level: Int, cellX: Int, cellZ: Int, open: Boolean) {
        val packed = getRoom(player, cellX, cellZ, level)
        val roomType = packed shr 2
        val variant =
            if (open) {
                PohDefinitions.stairDownVariant(roomType)
            } else {
                PohDefinitions.stairBaseVariant(roomType)
            }
        if (variant != null) {
            setRoomGrid(player, cellX, cellZ, level, variant.roomType, packed and 3)
        }
    }

    fun connect(player: Player, lowerLevel: Int, cellX: Int, cellZ: Int): Boolean {
        val lower = standing(player, lowerLevel, cellX, cellZ) ?: return false
        val upper = standing(player, lowerLevel + 1, cellX, cellZ) ?: return false
        val partner = endAbove[lower] ?: return false
        if (upper == entrance.rowId) return true
        val lowerRoom = getRoom(player, cellX, cellZ, lowerLevel)
        val upperRoom = getRoom(player, cellX, cellZ, lowerLevel + 1)
        return upper == partner.rowId && lowerRoom and 3 == upperRoom and 3
    }

    /** What [room] would need to join the stairs of [from] on the floor next to it, if it can. */
    fun missingEnd(
        player: Player,
        from: RoomRef,
        room: PohRoomRow,
        goingUp: Boolean,
    ): FurnitureRow? {
        val stairs = standing(player, from.level, from.cellX, from.cellZ) ?: return null
        val end = (if (goingUp) endAbove[stairs] else endBelow[stairs]) ?: return null
        val fits = room.hotspot.getOrNull(HOTSPOT)?.builddata.orEmpty().map { it.rowId }
        return when {
            menuRowOf(end.rowId) in fits -> end
            goingUp && entrance.rowId in fits -> entrance
            else -> null
        }
    }
}

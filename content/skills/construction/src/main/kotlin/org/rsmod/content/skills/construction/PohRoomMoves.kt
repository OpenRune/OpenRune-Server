package org.rsmod.content.skills.construction

import org.rsmod.content.skills.construction.PohInstance.Companion.forEachRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.getRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.isIndoor
import org.rsmod.content.skills.construction.PohInstance.Companion.relocateRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.setRoomGrid
import org.rsmod.content.skills.construction.PohRoomPlacement.Companion.floorRestrictionError
import org.rsmod.game.entity.Player

internal data class RoomRef(
    val level: Int,
    val cellX: Int,
    val cellZ: Int,
    val roomType: Int,
    val rotation: Int,
)

internal object PohRoomMoves {
    /** Why [room] and the rooms its stairs lead to can't move there, or null when they can. */
    fun refusal(player: Player, room: RoomRef, destX: Int, destZ: Int, destLevel: Int): String? {
        val column = column(player, room)
        val shift = destLevel - room.level
        val sameCell = destX == room.cellX && destZ == room.cellZ
        for (part in column) {
            val level = part.level + shift
            if (level !in CELLAR..UPSTAIRS) return OUT_OF_REACH
            val vacated = sameCell && column.any { it.level == level }
            if (hasRoom(player, destX, destZ, level) && !vacated) return ROOM_IN_THE_WAY
            val roomRow = PohDefinitions.roomsByRoomType[part.roomType]
            if (shift != 0 && roomRow != null) {
                floorRestrictionError(level, roomRow)?.let { return it }
            }
        }
        val levels = column.map { it.level }
        if (UPSTAIRS - shift in levels && GROUND - shift !in levels) {
            if (sameCell && GROUND in levels) return ABOVE_ITSELF
            val below = getRoom(player, destX, destZ, GROUND)
            if (below == 0 || !isIndoor(below shr 2)) return NO_SUPPORT
        }
        val leavesRoomAbove = hasRoom(player, room.cellX, room.cellZ, UPSTAIRS) && UPSTAIRS !in levels
        if (GROUND in levels && leavesRoomAbove) return SUPPORTS_ANOTHER
        if (!sameCell && disconnected(player, column, destX, destZ, destLevel)) {
            return OUT_OF_REACH
        }
        return null
    }

    fun move(
        player: Player,
        room: RoomRef,
        destX: Int,
        destZ: Int,
        destLevel: Int,
        rotation: Int,
    ) {
        val shift = destLevel - room.level
        for (part in column(player, room)) {
            val level = part.level + shift
            relocateRoom(
                player,
                part.cellX,
                part.cellZ,
                part.level,
                destX,
                destZ,
                level,
                part.roomType,
                rotation,
            )
            moveContents(player, part, destX, destZ, level)
        }
    }

    fun rotate(player: Player, room: RoomRef, rotation: Int) {
        for (part in column(player, room)) {
            setRoomGrid(player, part.cellX, part.cellZ, part.level, part.roomType, rotation)
        }
    }

    /** [room] with the rooms its stairs lead to, which only ever move together. */
    internal fun column(player: Player, room: RoomRef): List<RoomRef> =
        generateSequence(linkedRoom(player, room, -1)) { linkedRoom(player, it, -1) }.toList() +
            room +
            generateSequence(linkedRoom(player, room, 1)) { linkedRoom(player, it, 1) }

    private fun disconnected(
        player: Player,
        column: List<RoomRef>,
        destX: Int,
        destZ: Int,
        destLevel: Int,
    ): Boolean {
        if (destLevel == UPSTAIRS) return false
        val moving = column.map { Triple(it.cellX, it.cellZ, it.level) }.toSet()
        var remaining = 0
        var touches = false
        forEachRoom(player) { level, cellX, cellZ, _, _ ->
            if (level != destLevel || Triple(cellX, cellZ, level) in moving) return@forEachRoom
            remaining++
            val adjacent =
                (cellX == destX && (cellZ == destZ - 1 || cellZ == destZ + 1)) ||
                    (cellZ == destZ && (cellX == destX - 1 || cellX == destX + 1))
            if (adjacent) touches = true
        }
        return remaining > 0 && !touches
    }

    private fun linkedRoom(player: Player, from: RoomRef, step: Int): RoomRef? {
        val level = from.level + step
        if (level !in CELLAR..UPSTAIRS) return null
        val lowerLevel = minOf(level, from.level)
        if (!PohStairs.connect(player, lowerLevel, from.cellX, from.cellZ)) return null
        val packed = getRoom(player, from.cellX, from.cellZ, level)
        return RoomRef(level, from.cellX, from.cellZ, packed shr 2, packed and 3)
    }

    private fun moveContents(player: Player, from: RoomRef, toX: Int, toZ: Int, toLevel: Int) {
        if (from.level == toLevel && from.cellX == toX && from.cellZ == toZ) return
        val prefix = "${from.level}_${from.cellX}_${from.cellZ}_"

        val furniture = PohBuildingMode.getSavedFurniture(player).filterKeys { it.startsWith(prefix) }
        for ((key, rowId) in furniture) {
            val hotspot = key.removePrefix(prefix).toIntOrNull() ?: continue
            PohBuildingMode.removeFurniture(player, from.level, from.cellX, from.cellZ, hotspot)
            PohBuildingMode.saveFurniture(player, toLevel, toX, toZ, hotspot, rowId)
        }

        PohPortalDestinations.move(player, prefix, "${toLevel}_${toX}_${toZ}_")
    }

    private const val CELLAR = 0
    private const val GROUND = 1
    private const val UPSTAIRS = 2

    private const val OUT_OF_REACH = "You can't move a room there."
    private const val ROOM_IN_THE_WAY = "There is already a room there."
    private const val NO_SUPPORT = "This room requires a supporting room below."
    private const val ABOVE_ITSELF = "You can't move it above itself. It would fall down."
    private const val SUPPORTS_ANOTHER =
        "That room is supporting something else, so it can't be moved."
}

package org.rsmod.content.skills.construction

import org.rsmod.content.skills.construction.PohInstance.Companion.getRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasRoom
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
    fun stairsConnectUpward(player: Player, lowerLevel: Int, cellX: Int, cellZ: Int): Boolean {
        val prefix = "${lowerLevel}_${cellX}_${cellZ}_"
        val hasOverlay = PohBuildingMode.getStairOverlays(player).keys.any { it.startsWith(prefix) }
        if (!hasOverlay) return false
        val packed = getRoom(player, cellX, cellZ, lowerLevel)
        if (packed == 0) return false
        return !PohDefinitions.isStairDownRoom(packed shr 2)
    }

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
            if (!hasRoom(player, destX, destZ, GROUND)) return NO_SUPPORT
        }
        val leavesRoomAbove = hasRoom(player, room.cellX, room.cellZ, UPSTAIRS) && UPSTAIRS !in levels
        return if (GROUND in levels && leavesRoomAbove) SUPPORTS_ANOTHER else null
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
    private fun column(player: Player, room: RoomRef): List<RoomRef> =
        listOfNotNull(
            room,
            linkedRoom(player, room, room.level - 1),
            linkedRoom(player, room, room.level + 1),
        )

    private fun linkedRoom(player: Player, from: RoomRef, level: Int): RoomRef? {
        if (level !in CELLAR..UPSTAIRS) return null
        val packed = getRoom(player, from.cellX, from.cellZ, level)
        if (packed == 0) return null
        val lowerLevel = minOf(level, from.level)
        if (!stairsConnectUpward(player, lowerLevel, from.cellX, from.cellZ)) return null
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

        val overlays = PohBuildingMode.getStairOverlays(player).filterKeys { it.startsWith(prefix) }
        for ((key, rowId) in overlays) {
            val hotspot = key.removePrefix(prefix).toIntOrNull() ?: continue
            PohBuildingMode.removeStairOverlay(player, from.level, from.cellX, from.cellZ, hotspot)
            PohBuildingMode.saveStairOverlay(player, toLevel, toX, toZ, hotspot, rowId)
        }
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

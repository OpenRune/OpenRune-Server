package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.map.CoordGrid

object PlunderRooms {
    /** Where the pyramid lets everyone out, in front of its northern door. */
    val OUTSIDE = CoordGrid(3288, 2801)

    private val rooms = PyramidPlunderRoomRow.all().associateBy { it.number }

    val first: PyramidPlunderRoomRow
        get() = rooms.getValue(1)

    val count: Int
        get() = rooms.size

    val numbers: Set<Int>
        get() = rooms.keys

    fun byNumber(number: Int): PyramidPlunderRoomRow? = rooms[number]

    fun at(coords: CoordGrid): PyramidPlunderRoomRow? =
        rooms.values.firstOrNull { room ->
            coords.level == room.southWest.level &&
                coords.x in room.southWest.x..room.northEast.x &&
                coords.z in room.southWest.z..room.northEast.z
        }

    fun after(room: PyramidPlunderRoomRow): PyramidPlunderRoomRow? = byNumber(room.number + 1)
}

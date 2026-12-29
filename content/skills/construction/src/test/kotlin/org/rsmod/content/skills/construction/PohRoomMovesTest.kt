package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.table.FurnitureRow
import org.rsmod.game.entity.Player

@Isolated
class PohRoomMovesTest {
    @Test
    fun `an upstairs hall is refused where its ground floor half would replace a room`() {
        val player = houseWithStairs()
        player.place(PARLOUR, x = 5, level = GROUND)
        PohBuildingMode.saveFurniture(player, GROUND, 5, Z, 0, CHAIR)
        val before = player.rooms()

        player.tryMove(player.roomAt(x = 3, level = UPSTAIRS), x = 5, level = UPSTAIRS)

        assertEquals(before, player.rooms())
        assertEquals(CHAIR, PohBuildingMode.getSavedFurniture(player)["1_5_${Z}_0"])
    }

    @Test
    fun `a ground floor hall is refused where its cellar half would replace a room`() {
        val player = Player()
        player.joinedRooms(PohDefinitions.DUNGEON_STAIRS_ROOM_TYPE, CELLAR)
        player.place(DUNGEON_CORRIDOR, x = 5, level = CELLAR)
        val before = player.rooms()

        player.tryMove(player.roomAt(x = 3, level = GROUND), x = 5, level = GROUND)

        assertEquals(before, player.rooms())
    }

    @Test
    fun `a cellar is refused when the room above it holds up another one`() {
        val player = Player()
        player.joinedRooms(PohDefinitions.DUNGEON_STAIRS_ROOM_TYPE, CELLAR)
        player.place(BEDROOM, x = 3, level = UPSTAIRS)
        val before = player.rooms()

        player.tryMove(player.roomAt(x = 3, level = CELLAR), x = 5, level = CELLAR)

        assertEquals(before, player.rooms())
    }

    @Test
    fun `both halves of a staircase move to free ground from either floor`() {
        for (level in listOf(GROUND, UPSTAIRS)) {
            val player = houseWithStairs()
            PohBuildingMode.saveFurniture(player, UPSTAIRS, 3, Z, 2, CHAIR)
            val lower = player.roomAt(x = 3, level = GROUND).roomType
            val upper = player.roomAt(x = 3, level = UPSTAIRS).roomType

            assertNull(player.tryMove(player.roomAt(x = 3, level = level), x = 5, level = level))

            assertEquals(mapOf((GROUND to 5) to lower, (UPSTAIRS to 5) to upper), player.rooms())
            assertEquals(
                mapOf(
                    "1_5_${Z}_0" to stairs.rowId,
                    "2_5_${Z}_0" to PohStairs.downEndOf(stairs).rowId,
                    "2_5_${Z}_2" to CHAIR,
                ),
                PohBuildingMode.getSavedFurniture(player),
            )
        }
    }

    @Test
    fun `both halves of a staircase turn together from either floor`() {
        for (level in listOf(GROUND, UPSTAIRS)) {
            val player = houseWithStairs()

            PohRoomMoves.rotate(player, player.roomAt(x = 3, level = level), rotation = 1)

            assertEquals(1, player.roomAt(x = 3, level = GROUND).rotation)
            assertEquals(1, player.roomAt(x = 3, level = UPSTAIRS).rotation)
        }
    }

    @Test
    fun `a lone upstairs room still needs a room below`() {
        val player = Player()
        player.place(PARLOUR, x = 3, level = GROUND)
        player.place(BEDROOM, x = 3, level = UPSTAIRS)

        assertNotNull(player.tryMove(player.roomAt(x = 3, level = UPSTAIRS), x = 5, level = UPSTAIRS))
        player.place(PARLOUR, x = 5, level = GROUND)
        assertNull(player.tryMove(player.roomAt(x = 3, level = UPSTAIRS), x = 5, level = UPSTAIRS))
    }

    @Test
    fun `only both ends of one staircase facing the same way join two floors`() {
        val player = houseWithStairs()
        assertTrue(PohStairs.connect(player, GROUND, 3, Z))

        PohInstance.setRoomGrid(player, 3, Z, UPSTAIRS, HALL, rotation = 1)
        assertFalse(PohStairs.connect(player, GROUND, 3, Z))

        PohInstance.setRoomGrid(player, 3, Z, UPSTAIRS, HALL, rotation = 0)
        PohStairs.place(player, UPSTAIRS, 3, Z, FurnitureRow.getRow("dbrow.poh_stairs_teak_down"))
        assertFalse(PohStairs.connect(player, GROUND, 3, Z))

        PohBuildingMode.removeFurniture(player, UPSTAIRS, 3, Z, 0)
        assertFalse(PohStairs.connect(player, GROUND, 3, Z))
    }

    private fun houseWithStairs(): Player = Player().apply { joinedRooms(HALL, GROUND) }

    private fun Player.joinedRooms(lowerType: Int, lowerLevel: Int) {
        place(lowerType, x = 3, level = lowerLevel)
        place(HALL, x = 3, level = lowerLevel + 1)
        PohStairs.place(this, lowerLevel, 3, Z, stairs)
        PohStairs.place(this, lowerLevel + 1, 3, Z, PohStairs.downEndOf(stairs))
    }

    private fun Player.place(roomType: Int, x: Int, level: Int) =
        PohInstance.setRoomGrid(this, x, Z, level, roomType, rotation = 0)

    private fun Player.tryMove(room: RoomRef, x: Int, level: Int): String? {
        val refusal = PohRoomMoves.refusal(this, room, x, Z, level)
        if (refusal == null) PohRoomMoves.move(this, room, x, Z, level, room.rotation)
        return refusal
    }

    private fun Player.roomAt(x: Int, level: Int): RoomRef {
        val packed = PohInstance.getRoom(this, x, Z, level)
        return RoomRef(level, x, Z, packed shr 2, packed and 3)
    }

    private fun Player.rooms(): Map<Pair<Int, Int>, Int> = buildMap {
        PohInstance.forEachRoom(this@rooms) { level, x, _, roomType, _ -> put(level to x, roomType) }
    }

    private companion object {
        const val CELLAR = 0
        const val GROUND = 1
        const val UPSTAIRS = 2
        const val Z = 3

        const val PARLOUR = 1
        const val BEDROOM = 5
        const val HALL = 7
        const val DUNGEON_CORRIDOR = 17

        const val CHAIR = 1

        val stairs: FurnitureRow by lazy { FurnitureRow.getRow("dbrow.poh_stairs_oak") }

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(240).close()
        }
    }
}

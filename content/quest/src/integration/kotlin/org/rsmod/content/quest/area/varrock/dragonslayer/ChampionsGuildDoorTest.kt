package org.rsmod.content.quest.area.varrock.dragonslayer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/** Recorded doors swing open and let their player through on the tick the click fires. */
class ChampionsGuildDoorTest {
    @Test
    fun GameTestState.`a click in front of the door steps through on the same tick`() =
        runGameTest(ChampionsGuildDoor::class) {
            val door = placeMapLoc(DOOR, "loc.championdoor", LocShape.WallStraight, LocAngle.South)
            player.teleport(INSIDE)
            advance(ticks = 1)

            player.opLoc1(door)
            advance(ticks = 1)
            assertEquals(DOOR, player.coords)

            advance(ticks = 3)
            assertEquals(DOOR, player.coords)
        }

    @Test
    fun GameTestState.`walking up to the door steps through once and one tile a tick`() =
        runGameTest(ChampionsGuildDoor::class) {
            val door = placeMapLoc(DOOR, "loc.championdoor", LocShape.WallStraight, LocAngle.South)
            player.teleport(INSIDE.translateZ(-1))
            advance(ticks = 1)

            player.opLoc1(door)
            advance(ticks = 1)
            assertEquals(INSIDE, player.coords)

            advance(ticks = 5)
            assertEquals(DOOR, player.coords)
        }

    private companion object {
        val DOOR = CoordGrid(0, 51, 54, 44, 36)
        val INSIDE = DOOR.translateZ(-1)
    }
}

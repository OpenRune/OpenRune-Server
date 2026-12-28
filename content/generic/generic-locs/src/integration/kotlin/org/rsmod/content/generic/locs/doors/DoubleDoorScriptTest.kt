package org.rsmod.content.generic.locs.doors

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

class DoubleDoorScriptTest {
    @Test
    fun GameTestState.`two same tick clicks open both panels and the panels expire together`() =
        runGameTest(DoubleDoorScript::class) {
            val left = placeMapLoc(LEFT_TILE, LEFT, LocShape.WallStraight, LocAngle.West)
            val right = placeMapLoc(RIGHT_TILE, RIGHT, LocShape.WallStraight, LocAngle.West)
            player.teleport(LEFT_TILE.translateX(1))
            val second = registerPlayer(RIGHT_TILE.translateX(1))
            advance(1)
            player.opLoc1(left)
            second.opLoc1(right)
            advanceUntil({ !locExists(left) && !locExists(right) }, timeoutTicks = 10)

            val openLeft = at(LEFT_TILE, OPEN_LEFT)
            val openRight = at(RIGHT_TILE, OPEN_RIGHT)
            assertEquals(LocAngle.South, openLeft.angle)
            assertEquals(LocAngle.North, openRight.angle)
            unregisterPlayer(second)

            advance(98)
            assertTrue(locExists(openLeft))
            assertTrue(locExists(openRight))
            advance()
            assertTrue(locExists(left))
            assertTrue(locExists(right))
            assertFalse(locExists(openLeft))
            assertFalse(locExists(openRight))
        }

    @Test
    fun GameTestState.`opening beside an already open panel does not replace it and close restores both`() =
        runGameTest(DoubleDoorScript::class) {
            val left = placeMapLoc(LEFT_TILE, LEFT, LocShape.WallStraight, LocAngle.West)
            val openRight = placeMapLoc(RIGHT_TILE, OPEN_RIGHT, LocShape.WallStraight, LocAngle.North)
            registerPlayer(LEFT_TILE)
            player.teleport(LEFT_TILE.translateX(1))
            advance(1)
            player.opLoc1(left)
            advanceUntil({ !locExists(left) }, timeoutTicks = 10)

            assertEquals(openRight, at(RIGHT_TILE, OPEN_RIGHT))
            player.opLoc1(at(LEFT_TILE, OPEN_LEFT))
            advanceUntil({ locExists(left) }, timeoutTicks = 10)
            assertEquals(left, at(LEFT_TILE, LEFT))
            assertEquals(LocAngle.West, at(RIGHT_TILE, RIGHT).angle)
            assertFalse(locExists(openRight))
        }

    @Test
    fun GameTestState.`mirrored single door swings on its hinge and closes on its original tile`() =
        runGameTest(DoubleDoorScript::class, DoorScript::class) {
            val door = placeMapLoc(LEFT_TILE, "loc.wallkit_shayzien_door01_r", LocShape.WallStraight, LocAngle.North)
            player.teleport(LEFT_TILE)
            advance(1)
            player.opLoc1(door)
            advanceUntil({ !locExists(door) }, timeoutTicks = 10)

            val opened = at(RIGHT_TILE, "loc.wallkit_shayzien_door01_r_open")
            assertEquals(LocAngle.West, opened.angle)
            advance(100)
            assertTrue(locExists(opened))
            player.opLoc1(opened)
            advanceUntil({ locExists(door) }, timeoutTicks = 10)

            assertEquals(door, at(LEFT_TILE, "loc.wallkit_shayzien_door01_r"))
            assertFalse(locExists(opened))
            advance(500)
            assertEquals(door, at(LEFT_TILE, "loc.wallkit_shayzien_door01_r"))
            assertFalse(locExists(opened))
        }

    private fun GameTestScope.at(coords: CoordGrid, name: String): BoundLocInfo {
        val type = checkNotNull(ServerCacheManager.getObject(name))
        val loc = findLocs(coords).single { it.coords == coords && it.id == type.id }
        return BoundLocInfo(loc, type)
    }

    private companion object {
        const val LEFT = "loc.archeuus_door_double_left_blue"
        const val RIGHT = "loc.archeuus_door_double_right_blue"
        const val OPEN_LEFT = "loc.archeuus_door_double_left_blue_open"
        const val OPEN_RIGHT = "loc.archeuus_door_double_right_blue_open"
        val LEFT_TILE = CoordGrid(3204, 3204, 0)
        val RIGHT_TILE = LEFT_TILE.translateZ(1)
    }
}

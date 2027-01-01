package org.rsmod.content.generic.locs.doors

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.generic.locs.gate.PicketGate
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

class DoorGateInviswallTest {
    @Test
    fun GameTestState.`single door swaps its closed tile to an inviswall while open`() =
        runGameTest(DoorScript::class) {
            val closed =
                placeMapLoc(
                    DOOR_TILE,
                    "loc.newbie_door1",
                    LocShape.WallStraight,
                    LocAngle.West,
                )
            val inviswall = checkNotNull(ServerCacheManager.getObject("loc.inviswall"))
            player.teleport(DOOR_TILE)
            advance(1)
            player.opLoc1(closed)
            advanceUntil({ !locExists(closed) }, timeoutTicks = 10)

            assertTrue(locExists(DOOR_TILE, inviswall))
            assertEquals(
                LocAngle.North,
                at(DOOR_TILE.translateX(-1), "loc.inactivepoordoor").angle,
            )
            advanceUntil({ player.coords == DOOR_TILE.translateX(-1) }, timeoutTicks = 10)

            advanceUntil({ locExists(closed) }, timeoutTicks = 10)
            assertFalse(locExists(DOOR_TILE, inviswall))
        }

    @Test
    fun GameTestState.`single door keeps legacy open and close behaviour by default`() =
        runGameTest(DoorScript::class) {
            val closed =
                placeMapLoc(
                    LEGACY_DOOR_TILE,
                    "loc.poordoor",
                    LocShape.WallStraight,
                    LocAngle.West,
                )
            val invisibleWall = checkNotNull(ServerCacheManager.getObject("loc.inviswall"))
            val start = LEGACY_DOOR_TILE.translateX(1)
            player.teleport(start)
            advance(1)
            player.opLoc1(closed)
            advanceUntil({ !locExists(closed) }, timeoutTicks = 10)

            assertFalse(locExists(LEGACY_DOOR_TILE, invisibleWall))
            assertTrue(player.coords.x >= LEGACY_DOOR_TILE.x)
            val opened = at(LEGACY_DOOR_TILE.translateX(-1), "loc.poordooropen")
            assertEquals(LocAngle.North, opened.angle)
            advance(10)
            assertTrue(locExists(opened))
            assertTrue(player.coords.x >= LEGACY_DOOR_TILE.x)

            player.opLoc1(opened)
            advanceUntil({ locExists(closed) }, timeoutTicks = 10)
            assertFalse(locExists(LEGACY_DOOR_TILE, invisibleWall))
            assertFalse(locExists(opened))
        }

    @Test
    fun GameTestState.`tutorial combat gate opens both leaves and swaps closed tiles`() =
        runGameTest(PicketGate::class) {
            val combatLeft =
                placeMapLoc(
                    COMBAT_LEFT_TILE,
                    "loc.newbiedoor4l",
                    LocShape.WallStraight,
                    LocAngle.East,
                )
            val combatRight =
                placeMapLoc(
                    COMBAT_RIGHT_TILE,
                    "loc.newbiedoor4r",
                    LocShape.WallStraight,
                    LocAngle.East,
                )
            val inviswall = checkNotNull(ServerCacheManager.getObject("loc.inviswall"))
            player.teleport(COMBAT_RIGHT_TILE.translateX(1))
            advance(1)
            player.opLoc1(combatRight)
            advanceUntil({ !locExists(combatLeft) && !locExists(combatRight) }, timeoutTicks = 10)

            assertTrue(locExists(COMBAT_LEFT_TILE, inviswall))
            assertTrue(locExists(COMBAT_RIGHT_TILE, inviswall))
            assertEquals(
                LocAngle.South,
                at(COMBAT_RIGHT_TILE.translateX(1), "loc.inacmetalgateopenl").angle,
            )
            assertEquals(
                LocAngle.North,
                at(COMBAT_LEFT_TILE.translateX(1), "loc.inacmetalgateopenl").angle,
            )
            advanceUntil({ player.coords == COMBAT_RIGHT_TILE }, timeoutTicks = 10)

            advanceUntil({ locExists(combatLeft) && locExists(combatRight) }, timeoutTicks = 10)
            assertFalse(locExists(COMBAT_LEFT_TILE, inviswall))
        }

    @Test
    fun GameTestState.`tutorial rat gate right half opens with the right open leaf`() =
        runGameTest(PicketGate::class) {
            val ratLeft =
                placeMapLoc(
                    RAT_LEFT_TILE,
                    "loc.newbiedoor5_l",
                    LocShape.WallStraight,
                    LocAngle.West,
                )
            val ratRight =
                placeMapLoc(
                    RAT_RIGHT_TILE,
                    "loc.newbiedoor5_r",
                    LocShape.WallStraight,
                    LocAngle.West,
                )
            val inviswall = checkNotNull(ServerCacheManager.getObject("loc.inviswall"))
            player.teleport(RAT_RIGHT_TILE.translateX(-1))
            advance(1)
            player.opLoc1(ratRight)
            advanceUntil({ !locExists(ratLeft) && !locExists(ratRight) }, timeoutTicks = 10)

            assertTrue(locExists(RAT_LEFT_TILE, inviswall))
            assertTrue(locExists(RAT_RIGHT_TILE, inviswall))
            assertEquals(
                LocAngle.South,
                at(RAT_LEFT_TILE.translateX(-1), "loc.inacmetalgateopenl").angle,
            )
            assertEquals(
                LocAngle.North,
                at(RAT_RIGHT_TILE.translateX(-1), "loc.inacmetalgateopenr").angle,
            )
            advanceUntil({ player.coords == RAT_RIGHT_TILE }, timeoutTicks = 10)

            advanceUntil({ locExists(ratLeft) && locExists(ratRight) }, timeoutTicks = 10)
            assertFalse(locExists(RAT_LEFT_TILE, inviswall))
        }

    @Test
    fun GameTestState.`picket gate keeps legacy open and close behaviour by default`() =
        runGameTest(PicketGate::class) {
            val left =
                placeMapLoc(
                    LEGACY_GATE_LEFT_TILE,
                    "loc.fencegate_l",
                    LocShape.WallStraight,
                    LocAngle.East,
                )
            val right =
                placeMapLoc(
                    LEGACY_GATE_RIGHT_TILE,
                    "loc.fencegate_r",
                    LocShape.WallStraight,
                    LocAngle.East,
                )
            val invisibleWall = checkNotNull(ServerCacheManager.getObject("loc.inviswall"))
            val start = LEGACY_GATE_LEFT_TILE.translateX(-1)
            player.teleport(start)
            advance(1)
            player.opLoc1(left)
            advanceUntil({ !locExists(left) && !locExists(right) }, timeoutTicks = 10)

            assertFalse(locExists(LEGACY_GATE_LEFT_TILE, invisibleWall))
            assertFalse(locExists(LEGACY_GATE_RIGHT_TILE, invisibleWall))
            assertTrue(player.coords.x <= LEGACY_GATE_LEFT_TILE.x)
            val openedLeft =
                at(LEGACY_GATE_LEFT_TILE.translateX(1), "loc.openfencegate_l")
            val openedRight =
                at(LEGACY_GATE_RIGHT_TILE.translate(2, 1), "loc.openfencegate_r")
            advance(10)
            assertTrue(locExists(openedLeft))
            assertTrue(locExists(openedRight))
            assertTrue(player.coords.x <= LEGACY_GATE_LEFT_TILE.x)

            player.opLoc1(openedLeft)
            advanceUntil({ locExists(left) && locExists(right) }, timeoutTicks = 10)
            assertFalse(locExists(openedLeft))
            assertFalse(locExists(openedRight))
            assertFalse(locExists(LEGACY_GATE_LEFT_TILE, invisibleWall))
        }

    private fun GameTestScope.at(coords: CoordGrid, name: String): BoundLocInfo {
        val type = checkNotNull(ServerCacheManager.getObject(name))
        val loc = findLocs(coords).single { it.coords == coords && it.id == type.id }
        return BoundLocInfo(loc, type)
    }

    private companion object {
        val DOOR_TILE = CoordGrid(3098, 3107, 0)
        val LEGACY_DOOR_TILE = CoordGrid(3098, 3115, 0)
        val LEGACY_GATE_LEFT_TILE = CoordGrid(3105, 3115, 0)
        val LEGACY_GATE_RIGHT_TILE = LEGACY_GATE_LEFT_TILE.translateZ(-1)
        val COMBAT_LEFT_TILE = CoordGrid(3094, 9503, 0)
        val COMBAT_RIGHT_TILE = CoordGrid(3094, 9502, 0)
        val RAT_LEFT_TILE = CoordGrid(3111, 9518, 0)
        val RAT_RIGHT_TILE = CoordGrid(3111, 9519, 0)
    }
}

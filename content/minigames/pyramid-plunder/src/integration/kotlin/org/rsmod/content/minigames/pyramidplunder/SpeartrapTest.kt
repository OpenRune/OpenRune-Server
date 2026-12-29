package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class SpeartrapTest {
    @Test
    fun GameTestState.`disarming the trap leads through its invisible wall`() = runTrapTest { trap ->
        val xp = player.statMap.getXP(THIEVING)

        random.next = SUCCESS
        player.opLoc1(trap)
        advance(ticks = 4)
        assertEquals(IN_FRONT, player.coords)
        advance()
        assertEquals(BEHIND_WALL, player.coords)
        advance()
        assertEquals(BEHIND, player.coords)
        assertTrue(player.speartrapArmed)

        advance()
        assertFalse(player.speartrapArmed)
        assertEquals(xp + 10, player.statMap.getXP(THIEVING))
        assertEquals(99, player.statMap.getCurrentLevel(HITPOINTS).toInt())
    }

    @Test
    fun GameTestState.`failing to disarm the trap hurts and pushes the player back a tile`() =
        runTrapTest { trap ->
            random.next = FAILURE
            player.opLoc1(trap)
            advance(ticks = 4)
            assertEquals(IN_FRONT, player.coords)
            assertEquals(99, player.statMap.getCurrentLevel(HITPOINTS).toInt())

            advance()
            assertEquals(PUSHED_BACK, player.coords)
            assertTrue(player.speartrapArmed)
            assertEquals(98, player.statMap.getCurrentLevel(HITPOINTS).toInt())
        }

    @Test
    fun GameTestState.`walking onto the armed trap pushes the player off it two ticks later`() =
        runTrapTest {
            player.walk(ON_TRAP)
            advance(ticks = 2)
            assertEquals(ON_TRAP, player.coords)
            assertEquals(99, player.statMap.getCurrentLevel(HITPOINTS).toInt())

            advance()
            assertEquals(IN_FRONT, player.coords)
            assertTrue(player.speartrapArmed)
            assertEquals(98, player.statMap.getCurrentLevel(HITPOINTS).toInt())
        }

    private fun GameTestState.runTrapTest(body: GameTestScope.(BoundLocInfo) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            PlunderRunScript::class,
            SpeartrapScript::class,
        ) { deps ->
            for (stat in listOf(THIEVING, HITPOINTS)) {
                player.setBaseLevel(stat, 99)
                player.setCurrentLevel(stat, 99)
            }
            allocZoneCollision(PlunderRooms.first.entry)
            allocZoneCollision(BEHIND)
            for (x in WALLED_LANES) {
                placeMapLoc(
                    CoordGrid(x, WALL_Z),
                    "loc.inviswall",
                    LocShape.WallStraight,
                    LocAngle.South,
                )
            }
            repeat(PlunderRooms.count) { random.next = 0 }
            player.withProtectedAccess { with(deps.runs) { start() } }
            advance()
            player.teleport(IN_FRONT)
            advance()
            body(placeMapLoc(CoordGrid(1926, WALL_Z), "loc.ntk_speartrap_inmotion"))
        }

    class Deps @Inject constructor(val runs: PlunderRuns)

    private companion object {
        const val HITPOINTS = "stat.hitpoints"
        const val SUCCESS = 0
        const val FAILURE = 255
        const val WALL_Z = 4473
        val WALLED_LANES = 1926..1929
        val PUSHED_BACK = CoordGrid(1927, 4475)
        val IN_FRONT = CoordGrid(1927, 4474)
        val ON_TRAP = CoordGrid(1927, 4473)
        val BEHIND_WALL = CoordGrid(1927, 4472)
        val BEHIND = CoordGrid(1927, 4471)
    }
}

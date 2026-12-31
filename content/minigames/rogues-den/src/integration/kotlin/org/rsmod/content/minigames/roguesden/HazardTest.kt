package org.rsmod.content.minigames.roguesden

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid

/** The ticks are those of the live game. */
@Execution(ExecutionMode.SAME_THREAD)
class HazardTest {
    @Test
    fun GameTestState.`a trap throws out players who stop on it`() = runMazeTest {
        placeMapLoc(TRAP, MazeTrap.FloorSpikes.loc)
        startAt(TRAP.translateX(1))
        player.setCurrentLevel(AGILITY, 70)
        val agility = player.statMap.getXP(AGILITY)

        player.moveGameClick(TRAP)
        advance()
        assertEquals(TRAP, player.coords)
        advance()
        assertMessageNotSent(FLOOR_TRAP)
        advance()
        assertMessageSent(FLOOR_TRAP)

        advance(ticks = 3)
        assertEquals(TRAP, player.coords)
        advance()
        assertEquals(RoguesDen.LOBBY, player.coords)
        advance(ticks = 2)
        assertFalse(player.ui.containsModal(DIALOGUE))
        // The client is done loading the lobby.
        player.lastMapBuildComplete = Int.MAX_VALUE
        advance()
        assertTrue(player.ui.containsModal(DIALOGUE))
        assertEquals(agility + 3, player.statMap.getXP(AGILITY))
        finishDialogue()
    }

    @Test
    fun GameTestState.`moving on in the next tick never sets off a trap`() = runMazeTest {
        placeMapLoc(TRAP, MazeTrap.FloorSpikes.loc)
        startAt(TRAP.translateX(1))
        player.moveGameClick(TRAP)
        advance()
        player.moveGameClick(TRAP.translateX(-1))
        advance()
        assertEquals(TRAP.translateX(-1), player.coords)
        advance(ticks = 3)
        assertEquals(TRAP.translateX(-1), player.coords)
        assertFalse(player.isDelayed)
    }

    @Test
    fun GameTestState.`searching a trap disarms it for a while`() = runMazeTest {
        val crusher = placeMapLoc(TRAP, MazeTrap.Crusher.loc, angle = LocAngle.South)
        startAt(TRAP.translateX(1))

        player.opLoc5(crusher)
        advance()
        assertEquals(79, player.statMap.getCurrentLevel(THIEVING).toInt())
        advance(ticks = 2)
        assertMessageSent("You temporarily disarm the trap!")
        assertEquals(TRAP, player.coords)

        advance(ticks = 5)
        assertEquals(TRAP, player.coords)
        assertFalse(player.isDelayed)
        advance(ticks = 6)
        assertTrue(player.isDelayed)
    }

    @Test
    fun GameTestState.`stepping up to a pendulum makes players dive under it`() = runMazeTest {
        placeMapLoc(CoordGrid(3040, 4997, 1), MazeSweeper.Pendulum.loc, angle = LocAngle.South)
        startAt(CoordGrid(3043, 4999, 1))

        player.moveGameClick(CoordGrid(3042, 4999, 1))
        advance()
        assertEquals(CoordGrid(3042, 4999, 1), player.coords)
        advance()
        assertEquals(CoordGrid(3040, 4999, 1), player.coords)
        assertEquals(77, player.statMap.getCurrentLevel(AGILITY).toInt())
        advance(ticks = 2)
        assertEquals(CoordGrid(3039, 4999, 1), player.coords)
        advance()
        assertFalse(player.isDelayed)
    }

    @Test
    fun GameTestState.`players without Agility left don't get past a blade`() = runMazeTest {
        placeMapLoc(CoordGrid(2968, 5016, 1), MazeSweeper.TimedBlade.loc, angle = LocAngle.North)
        startAt(CoordGrid(2970, 5016, 1))
        player.setCurrentLevel(AGILITY, 2)

        player.moveGameClick(CoordGrid(2969, 5016, 1))
        advance(ticks = 5)
        assertEquals(RoguesDen.LOBBY, player.coords)
        advance(ticks = 2)
        finishDialogue()
    }

    private fun GameTestScope.startAt(coords: CoordGrid) {
        allocZoneCollision(RoguesDen.LOBBY)
        allocZoneCollision(coords)
        player.teleport(coords)
        player.enableWalk()
        advance(ticks = 2)
    }

    private fun GameTestState.runMazeTest(body: GameTestScope.() -> Unit) =
        runGameTest(MazeScript::class, HazardScript::class) {
            for (stat in listOf(THIEVING, AGILITY)) {
                player.setBaseLevel(stat, 80)
                player.setCurrentLevel(stat, 80)
            }
            body()
        }

    private companion object {
        const val FLOOR_TRAP = "You triggered a floor trap!"
        const val DIALOGUE = "interface.chat_left"
        val TRAP = CoordGrid(3011, 5004, 1)
    }
}

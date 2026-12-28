package org.rsmod.content.minigames.roguesden

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
class MazeObstacleTest {
    @Test
    fun GameTestState.`grills only let players through in one direction`() = runMazeTest {
        val grill = wall(3024, 5001, "loc.roguesden_obstacle_blocking_door_enter", LocAngle.West)
        startAt(tile(3024, 5001))
        player.opLoc1(grill)
        advance(ticks = 3)
        assertEquals(tile(3023, 5001), player.coords)

        advance(ticks = 2)
        player.opLoc1(grill)
        advance(ticks = 3)
        assertEquals(tile(3023, 5001), player.coords)
    }

    @Test
    fun GameTestState.`passageways lead four tiles further`() = runMazeTest {
        val passage = wall(2957, 5069, "loc.roguesden_passage_across", LocAngle.South)
        startAt(tile(2957, 5068))
        player.opLoc1(passage)
        advance(ticks = 2)
        assertEquals(tile(2957, 5072), player.coords)
    }

    @Test
    fun GameTestState.`picking a lock takes level 80 and ten levels`() = runMazeTest {
        val door = wall(2967, 5061, "loc.roguesden_obstacle_door", LocAngle.East)
        startAt(tile(2967, 5061))
        player.setBaseLevel(THIEVING, 79)
        player.opLoc1(door)
        advance(ticks = 5)
        assertEquals(tile(2967, 5061), player.coords)

        player.setBaseLevel(THIEVING, 80)
        player.opLoc1(door)
        advance(ticks = 6)
        assertEquals(tile(2968, 5061), player.coords)
        assertEquals(70, level(THIEVING))
    }

    @Test
    fun GameTestState.`contortion bars cost five Agility levels`() = runMazeTest {
        val bars =
            placeMapLoc(
                tile(3049, 4997),
                "loc.roguesden_obstacle_contortion_bars",
                angle = LocAngle.North,
            )
        startAt(tile(3050, 4997))
        player.setCurrentLevel(AGILITY, 4)
        player.opLoc1(bars)
        advance(ticks = 2)
        assertEquals(tile(3050, 4997), player.coords)

        player.setCurrentLevel(AGILITY, 80)
        player.opLoc1(bars)
        advance(ticks = 2)
        assertEquals(tile(3048, 4997), player.coords)
        assertEquals(75, level(AGILITY))
    }

    @Test
    fun GameTestState.`swinging along a ledge costs a level for each tile but the ends`() =
        runMazeTest {
            val ledges =
                (2989..2993).map {
                    placeMapLoc(
                        tile(it, 5004),
                        "loc.roguesden_obstacle_wall_hanging_ledge",
                        angle = LocAngle.South,
                    )
                }
            startAt(tile(2994, 5004))
            player.opLoc1(ledges.last())
            advance(ticks = 2)
            assertEquals(tile(2993, 5004), player.coords)
            advance(ticks = 2)
            assertEquals(tile(2992, 5004), player.coords)
            assertEquals(79, level(AGILITY))
            advance(ticks = 10)
            assertEquals(tile(2988, 5004), player.coords)
            assertEquals(76, level(AGILITY))
            assertFalse(player.isDelayed)
        }

    @Test
    fun GameTestState.`players who run out of Agility leave the maze`() = runMazeTest {
        val ledges =
            (5031..5034).map {
                placeMapLoc(
                    tile(2958, it),
                    "loc.roguesden_obstacle_floor_balancing_ledge",
                    LocShape.GroundDecor,
                )
            }
        startAt(tile(2958, 5030))
        player.opLoc1(ledges.first())
        advance(ticks = 7)
        assertEquals(tile(2958, 5035), player.coords)
        assertEquals(76, level(AGILITY))
        assertEquals(null, player.bas)

        startAt(tile(2958, 5030))
        player.setCurrentLevel(AGILITY, 1)
        player.opLoc1(ledges.first())
        advance(ticks = 10)
        finishDialogue()
        assertEquals(RoguesDen.LOBBY, player.coords)
    }

    @Test
    fun GameTestState.`leaving through the gallery pays for where the player went up`() =
        runMazeTest {
            val door = wall(2968, 5007, "loc.roguesden_gallery_door", LocAngle.South)
            val passage = wall(2968, 5008, "loc.roguesden_passage_up", LocAngle.South)
            startAt(tile(2968, 5006))
            allocZoneCollision(CoordGrid(2968, 5010, 2))
            player.opLoc1(door)
            advance(ticks = 2)
            finishDialogue(1)
            advance(ticks = 3)
            assertEquals(tile(2968, 5007), player.coords)
            assertEquals(1, player.vars["varbit.roguesden_gallery"])

            player.opLoc1(passage)
            advance(ticks = 2)
            assertEquals(CoordGrid(2968, 5010, 2), player.coords)

            val nearSafes = CoordGrid(3029, 5039, 2)
            allocZoneCollision(nearSafes)
            player.teleport(nearSafes)
            advance()
            val ladder =
                placeMapLoc(
                    CoordGrid(3029, 5040, 2),
                    "loc.roguesden_passage_down",
                    angle = LocAngle.North,
                )
            player.setCurrentLevel(AGILITY, 70)
            val agility = player.statMap.getXP(AGILITY)
            player.opLoc1(ladder)
            advance(ticks = 6)
            finishDialogue()
            assertEquals(RoguesDen.LOBBY, player.coords)
            assertEquals(agility + 7, player.statMap.getXP(AGILITY))
            assertEquals(0, player.vars["varbit.roguesden_gallery"])
        }

    private fun GameTestScope.level(stat: String) = player.statMap.getCurrentLevel(stat).toInt()

    private fun GameTestScope.wall(x: Int, z: Int, type: String, angle: LocAngle): BoundLocInfo =
        placeMapLoc(tile(x, z), type, LocShape.WallStraight, angle)

    private fun GameTestScope.startAt(coords: CoordGrid) {
        allocZoneCollision(RoguesDen.LOBBY)
        for (dx in -8..8 step 8) for (dz in -8..8 step 8) {
            allocZoneCollision(coords.translate(dx, dz))
        }
        player.teleport(coords)
        advance(ticks = 2)
    }

    private fun GameTestState.runMazeTest(body: GameTestScope.() -> Unit) =
        runGameTest(
            MazeScript::class,
            MazeDoorScript::class,
            ClimbingScript::class,
            GalleryScript::class,
        ) {
            for (stat in listOf(THIEVING, AGILITY)) {
                player.setBaseLevel(stat, 80)
                player.setCurrentLevel(stat, 80)
            }
            body()
        }

    private companion object {
        fun tile(x: Int, z: Int) = CoordGrid(x, z, level = 1)
    }
}

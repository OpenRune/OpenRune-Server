package org.rsmod.content.minigames.roguesden

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class MazeVisitTest {
    @Test
    fun GameTestState.`brian lets skilled players into his maze`() = runMazeTest {
        player.setBaseLevel(AGILITY, 49)
        talkTo("npc.roguesden_mazemaster")
        finishDialogue(1)
        assertEquals(0, player.vars[ACCESS])

        player.setBaseLevel(AGILITY, 50)
        talkTo("npc.roguesden_mazemaster")
        finishDialogue(2, 1, 1)
        assertEquals(1, player.vars[ACCESS])
    }

    @Test
    fun GameTestState.`the maze takes no items but hands out a jewel`() = runMazeTest {
        openDoor()
        assertEquals(DOOR, player.coords)
        finishDialogue()

        player.withProtectedAccess { vars[ACCESS] = 1 }
        player.inv.set(0, InvObj("obj.bones"))
        openDoor()
        assertEquals(DOOR, player.coords)
        finishDialogue()

        player.clearAllInvs()
        player.setCurrentLevel(AGILITY, 99)
        player.setCurrentLevel(PRAYER, 40)
        openDoor()
        assertEquals(DOOR.translateZ(1), player.coords)
        assertEquals(1, player.inv.count(RoguesDen.JEWEL))
        assertEquals(80, player.statMap.getCurrentLevel(AGILITY).toInt())
        assertEquals(0, player.statMap.getCurrentLevel(PRAYER).toInt())
    }

    @Test
    fun GameTestState.`leaving pays for the drained levels and undoes the maze`() = runMazeTest {
        val halfway = CoordGrid(3050, 5050, 1)
        enterMaze(halfway)
        player.inv.set(1, InvObj(RoguesDen.FLASH_POWDER, 5))
        player.setCurrentLevel(AGILITY, 70)
        player.setCurrentLevel(THIEVING, 75)
        val thieving = player.statMap.getXP(THIEVING)
        val agility = player.statMap.getXP(AGILITY)

        player.withProtectedAccess { opHeld1(0) }
        finishDialogue(1)
        advance()

        assertEquals(RoguesDen.LOBBY, player.coords)
        assertEquals(thieving + 29, player.statMap.getXP(THIEVING))
        assertEquals(agility + 58, player.statMap.getXP(AGILITY))
        assertEquals(80, player.statMap.getCurrentLevel(AGILITY).toInt())
        assertEquals(80, player.statMap.getCurrentLevel(PRAYER).toInt())
        assertTrue(player.inv.isEmpty())
    }

    @Test
    fun `the start of the maze pays nothing and the safes pay the most`() {
        val sections = MazeSections()
        assertEquals(0, sections.xpTenthsAt(CoordGrid(3056, 4992, 1)))
        assertEquals(3, sections.xpTenthsAt(CoordGrid(3010, 5005, 1)))
        assertEquals(18, sections.xpTenthsAt(CoordGrid(2969, 5100, 1)))
        assertEquals(72, sections.xpTenthsAt(CoordGrid(3027, 5034, 1)))
        assertEquals(100, sections.xpTenthsAt(CoordGrid(2991, 5053, 1)))
        assertEquals(120, sections.xpTenthsAt(CoordGrid(3019, 5047, 1)))
    }

    @Test
    fun GameTestState.`the jewel cannot be dropped in the maze`() = runMazeTest {
        enterMaze(CoordGrid(3050, 5050, 1))
        player.inv.set(1, InvObj("obj.bones"))

        player.withProtectedAccess { invDrop(0) }
        assertEquals(1, player.inv.count(RoguesDen.JEWEL))
        player.withProtectedAccess { invDrop(1) }
        assertFalse("obj.bones" in player.inv)
        advance(ticks = 2)
        player.withProtectedAccess { invDrop(0) }
        assertEquals(1, player.inv.count(RoguesDen.JEWEL))
    }

    private fun GameTestScope.enterMaze(coords: CoordGrid) {
        allocZoneCollision(RoguesDen.LOBBY)
        allocZoneCollision(coords)
        player.inv.set(0, InvObj(RoguesDen.JEWEL))
        player.teleport(coords)
        advance(ticks = 2)
        player.setCurrentLevel(PRAYER, 0)
    }

    private fun GameTestScope.openDoor() {
        allocZoneCollision(DOOR)
        allocZoneCollision(DOOR.translateZ(1))
        player.teleport(DOOR)
        advance()
        val door =
            placeMapLoc(DOOR, "loc.roguesden_mazeentrance", LocShape.WallStraight, LocAngle.North)
        player.opLoc1(door)
        advance(ticks = 5)
    }

    private fun GameTestState.runMazeTest(body: GameTestScope.() -> Unit) =
        runGameTest(MazeEntranceScript::class, MazeScript::class) {
            for (stat in listOf(THIEVING, AGILITY, PRAYER)) {
                player.setBaseLevel(stat, 80)
                player.setCurrentLevel(stat, 80)
            }
            player.clearAllInvs()
            player.observerUUID = 1L
            body()
        }

    private companion object {
        const val ACCESS = "varbit.roguesden_maze_access"
        const val PRAYER = "stat.prayer"
        val DOOR = CoordGrid(3056, 4991, 1)
    }
}

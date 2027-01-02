package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class PuzzleDoorTest {
    @Test
    fun GameTestState.`the right tile opens the mosaic door`() = runMazeTest {
        openMosaicDoor(RoguesDen.TILES.first())
        select("component.roguesden_mosaic:tile1")
        assertMessageSent("A perfect match!")
        assertFalse(player.ui.containsModal("interface.roguesden_mosaic"))
        assertTrue(player.inv.isEmpty())
        advance(ticks = 2)
        assertEquals(MOSAIC_DOOR.translateX(1), player.coords)
    }

    @Test
    fun GameTestState.`a wrong tile springs a trap`() = runMazeTest {
        openMosaicDoor(RoguesDen.TILES.last())
        select("component.roguesden_mosaic:tile1")
        assertTrue(player.ui.containsModal("interface.roguesden_mosaic"))
        select("component.roguesden_mosaic:tile4")
        assertMessageSent("You triggered a floor trap!")
        advance(ticks = 6)
        finishDialogue()
        assertEquals(RoguesDen.LOBBY, player.coords)
    }

    @Test
    fun GameTestState.`undoing the three turns opens the dial door`() = runMazeTest {
        val door = door(DIAL_DOOR, "loc.roguesden_puzzle_door_rotation", LocAngle.West)
        startAt(DIAL_DOOR)
        random.next = 1
        random.then = 0
        random.then = 1
        random.then = 0
        random.then = 2
        random.then = 1
        player.opLoc1(door)
        advance(ticks = 6)
        assertEquals(listOf(2, 3, 1, 0, 2, 1, 0, 0, 0), DIALS.map { player.vars[it] })

        select("component.roguesden_dials:dial_top_right", IfButtonOp.Op1)
        advance()
        select("component.roguesden_dials:dial_top_middle", IfButtonOp.Op2)
        advance()
        assertTrue(player.ui.containsModal("interface.roguesden_dials"))
        select("component.roguesden_dials:dial_top_middle", IfButtonOp.Op2)
        advance(ticks = 4)
        assertFalse(player.ui.containsModal("interface.roguesden_dials"))
        assertEquals(DIAL_DOOR.translateX(-1), player.coords)
    }

    private fun GameTestScope.openMosaicDoor(tile: String) {
        val door = door(MOSAIC_DOOR, "loc.roguesden_puzzle_door_mosaic", LocAngle.East)
        startAt(MOSAIC_DOOR)
        player.inv.set(0, InvObj(tile))
        player.opLoc1(door)
        advance()
        assertTrue(player.ui.containsModal("interface.roguesden_mosaic"))
    }

    private fun GameTestScope.select(button: String, op: IfButtonOp = IfButtonOp.Op1) {
        player.ifButton(ServerCacheManager.fromComponent(button), op = op)
        advance()
    }

    private fun GameTestScope.door(at: CoordGrid, type: String, angle: LocAngle): BoundLocInfo =
        placeMapLoc(at, type, LocShape.WallStraight, angle)

    private fun GameTestScope.startAt(coords: CoordGrid) {
        allocZoneCollision(RoguesDen.LOBBY)
        for (dx in -8..8 step 8) allocZoneCollision(coords.translateX(dx))
        player.teleport(coords)
        advance(ticks = 2)
    }

    private fun GameTestState.runMazeTest(body: GameTestScope.() -> Unit) =
        runGameTest(MazeScript::class, PuzzleDoorScript::class) {
            player.setBaseLevel(THIEVING, 80)
            player.setBaseLevel(AGILITY, 80)
            player.clearInv()
            body()
        }

    private companion object {
        val MOSAIC_DOOR = CoordGrid(3023, 5082, 1)
        val DIAL_DOOR = CoordGrid(3046, 5014, 1)
        val DIALS =
            listOf(
                "varbit.roguesden_puzzle_dial0",
                "varbit.roguesden_puzzle_dial1",
                "varbit.roguesden_puzzle_dial2",
                "varbit.roguesden_puzzle_dial3",
                "varbit.roguesden_puzzle_dial4",
                "varbit.roguesden_puzzle_dial5",
                "varbit.roguesden_puzzle_dial6",
                "varbit.roguesden_puzzle_dial7",
                "varbit.roguesden_puzzle_dial8",
            )
    }
}

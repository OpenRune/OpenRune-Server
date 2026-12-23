package org.rsmod.content.minigames.roguesden

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class RoguesDenItemsTest {
    @Test
    fun GameTestState.`the way in takes nobody with items and hands out one jewel`() =
        runInjectedGameTest(MazeEntrance::class, null, MazeEntrance::class) {
            carry(InvObj("obj.rope"))
            enter()
            assertEquals(ENTRANCE, player.coords)
            assertEquals(listOf(InvObj("obj.rope")), carried())

            carry()
            enter()
            assertEquals(ENTRANCE.translateZ(1), player.coords)
            assertEquals(listOf(InvObj(JEWEL)), carried())

            enter()
            assertEquals(listOf(InvObj(JEWEL)), carried())
        }

    @Test
    fun GameTestState.`a cracked safe gives one reward and only the maze's own items are lost`() =
        runInjectedGameTest(MazeSafe::class, null, MazeSafe::class) {
            for ((roll, reward) in listOf(0 to KIT, 7 to CRATE)) {
                carry(InvObj(JEWEL), InvObj(FLASH_POWDER, 4), InvObj(TILE), InvObj("obj.rope"))
                random.next = 0
                random.then = roll
                crackSafe()
                assertEquals(Maze.LOBBY, player.coords)
                assertEquals(setOf(InvObj("obj.rope"), InvObj(reward)), carried().toSet())
            }
        }

    @Test
    fun GameTestState.`a slip at the safe gives nothing`() =
        runInjectedGameTest(MazeSafe::class, null, MazeSafe::class) {
            carry(InvObj(JEWEL), InvObj("obj.rope"))
            random.next = 199
            random.then = 1
            crackSafe()
            assertEquals(Maze.LOBBY, player.coords)
            assertEquals(listOf(InvObj("obj.rope")), carried())
        }

    @Test
    fun GameTestState.`a crate turns into one piece or one kit`() =
        runInjectedGameTest(RogueRewards::class, null, RogueRewards::class) { rewards ->
            carry(*Array(28) { InvObj(CRATE) })
            run { with(rewards) { searchCrate(slot = 3) } }
            choose(1)
            choose(4)
            assertEquals(27, player.inv.count(CRATE))
            assertEquals(InvObj("obj.roguesden_boots"), player.inv[3])

            carry(InvObj(KIT, 2), InvObj(CRATE))
            run { with(rewards) { searchCrate(slot = 1) } }
            choose(2)
            assertEquals(listOf(InvObj(KIT, 3)), carried())
        }

    @Test
    fun GameTestState.`a crate that went missing gives nothing`() =
        runInjectedGameTest(RogueRewards::class, null, RogueRewards::class) { rewards ->
            for (answers in listOf(listOf(1, 1), listOf(2))) {
                carry(InvObj("obj.rope"), InvObj(CRATE))
                run { with(rewards) { searchCrate(slot = 1) } }
                player.inv[1] = null
                answers.forEach { choose(it) }
                assertEquals(listOf(InvObj("obj.rope")), carried())
            }
        }

    @Test
    fun GameTestState.`building takes one kit and needs room while kits are left`() =
        runInjectedGameTest(RogueRewards::class, null, RogueRewards::class) { rewards ->
            carry(InvObj(KIT, 2), *Array(27) { InvObj(TILE) })
            run { with(rewards) { buildFromKit() } }
            choose(3)
            assertEquals(InvObj(KIT, 2), player.inv[0])
            assertEquals(0, player.inv.count("obj.rope"))

            carry(InvObj(KIT), *Array(27) { InvObj(TILE) })
            run { with(rewards) { buildFromKit() } }
            choose(3)
            assertEquals(InvObj("obj.rope"), player.inv[0])
            assertEquals(27, player.inv.count(TILE))
        }

    @Test
    fun GameTestState.`the mosaic door keeps the tile it is given`() =
        runInjectedGameTest(MazeObstacles::class, null, MazeObstacles::class) { obstacles ->
            allocZoneCollision(DOOR)
            player.placeAt(DOOR)
            carry(InvObj(TILE), InvObj(JEWEL))
            run { with(obstacles) { placeTile(TILE) } }
            advance(ticks = 5)
            assertEquals(DOOR.translateX(1), player.coords)
            run { with(obstacles) { placeTile(TILE) } }
            assertEquals(listOf(InvObj(JEWEL)), carried())
        }

    private fun GameTestScope.enter() {
        allocZoneCollision(ENTRANCE)
        player.ifClose()
        player.placeAt(ENTRANCE)
        player.setVarBit("varbit.roguesden_maze_explained", 1)
        advance(ticks = 1)
        player.opLoc1(placeMapLoc(ENTRANCE, "loc.roguesden_mazeentrance", WALL, LocAngle.North))
        advance(ticks = 4)
    }

    private fun GameTestScope.crackSafe() {
        allocZoneCollision(SAFE_ROOM)
        allocZoneCollision(Maze.LOBBY)
        player.ifClose()
        player.placeAt(SAFE_ROOM)
        advance(ticks = 1)
        val safe = placeMapLoc(SAFE_ROOM, "loc.roguesden_walldecor_mazesafe", SAFE, LocAngle.West)
        player.opLoc1(safe)
        advance(ticks = 25)
    }

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        for ((slot, obj) in objs.withIndex()) player.inv[slot] = obj
    }

    private fun GameTestScope.carried(): List<InvObj> = player.inv.filterNotNull()

    private fun GameTestScope.choose(option: Int) {
        player.resumeActiveCoroutine(
            ResumePauseButtonInput("component.chatmenu:options", option)
        )
        advance(ticks = 1)
    }

    private fun GameTestScope.run(block: suspend ProtectedAccess.() -> Unit) {
        player.ifClose()
        advance(ticks = 1)
        player.withProtectedAccess(block)
        advance(ticks = 1)
    }

    private companion object {
        const val TILE = "obj.roguesden_puzzle_mosaic_tile1"
        val ENTRANCE = CoordGrid(3056, 4991, 1)
        val SAFE_ROOM = CoordGrid(3018, 5047, 1)
        val DOOR = CoordGrid(3023, 5082, 1)
        val WALL = LocShape.WallStraight
        val SAFE = LocShape.WallDecorStraightNoOffset
    }
}

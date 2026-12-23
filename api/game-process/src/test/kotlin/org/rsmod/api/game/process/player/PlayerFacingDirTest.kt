package org.rsmod.api.game.process.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.StepFactory
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.map.Direction
import org.rsmod.game.map.translate
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

class PlayerFacingDirTest {
    private val collision =
        CollisionFlagMap().apply {
            for (x in 3192..3208 step 8) {
                for (z in 3192..3208 step 8) {
                    allocateIfAbsent(x, z, 0)
                }
            }
        }
    private val movement =
        PlayerMovementProcessor(collision, RouteFactory(collision), StepFactory(collision), EventBus())
    private val facing = PlayerFaceSquareProcessor()

    @Test
    fun `the last step decides where the player looks`() {
        for (direction in Direction.entries) {
            val player = player()
            player.routeDestination.add(CENTRE.translate(direction, magnitude = 2))
            player.tick()
            player.tick()
            assertEquals(CENTRE.translate(direction, magnitude = 2), player.coords)
            assertEquals(direction, player.facingDir)
        }
    }

    @Test
    fun `a run round a corner ends facing the way of its second step`() {
        val corner = CENTRE.translate(1, 0)
        val player = player(corner.translate(0, 1))
        player.lastProcessedCoord = corner
        player.pendingStepCount = 2
        facing.process(player)
        assertEquals(Direction.North, player.facingDir)
    }

    @Test
    fun `a square faced after walking replaces the walking direction`() {
        val player = player()
        player.routeDestination.add(CENTRE.translate(1, 0))
        player.faceSquare(CENTRE.translate(-4, 1))
        player.tick()
        assertEquals(Direction.East, player.facingDir)
        player.tick()
        assertEquals(Direction.West, player.facingDir)
    }

    @Test
    fun `facing an entity counts only when it stands elsewhere on the same level`() {
        val player = player()
        player.facePlayer(player(CENTRE.translate(0, -3)))
        assertEquals(Direction.South, player.facingDir)
        player.facePlayer(player(CENTRE.translate(3, 3)))
        assertEquals(Direction.NorthEast, player.facingDir)
        player.facePlayer(player(CENTRE))
        player.facePlayer(player(CENTRE.translate(-3, 0).copy(level = 1)))
        assertEquals(Direction.NorthEast, player.facingDir)
    }

    private fun player(coords: CoordGrid = CENTRE): Player =
        Player().apply {
            this.coords = coords
            slotId = 1
            currentMapClock = 0
            processedMapClock = 0
            moveSpeed = MoveSpeed.Walk
        }

    private fun Player.tick() {
        previousCoords = coords
        pendingStepCount = 0
        currentMapClock++
        processedMapClock++
        movement.process(this)
        facing.process(this)
    }

    private companion object {
        val CENTRE = CoordGrid(3200, 3200)
    }
}

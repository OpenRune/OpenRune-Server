package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.content.minigames.roguesden.MazeSweeper.Dive
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/** All obstacles stand where the maze has them. */
@ResourceLock("ServerCacheManager")
class MazeHazardShapeTest {
    @Test
    fun `players dive under a pendulum and step clear of it`() {
        val pendulum = loc(3040, 4997, LocAngle.South, width = 3, length = 3)
        val dive = { x: Int, z: Int -> MazeSweeper.Pendulum.dive(pendulum, tile(x, z)) }

        assertEquals(Dive(LocAngle.West, tile(3040, 4999), walksOn = true), dive(3042, 4999))
        assertEquals(Dive(LocAngle.East, tile(3042, 4997), walksOn = true), dive(3040, 4997))
        assertNull(dive(3041, 4997))
        assertNull(dive(3043, 4999))
    }

    @Test
    fun `players dive past a timed blade to the tile behind it`() {
        val eastward = loc(2968, 5016, LocAngle.North, width = 1, length = 2)
        val northward = loc(2957, 5074, LocAngle.East, width = 1, length = 2)

        assertEquals(
            Dive(LocAngle.West, tile(2967, 5016), walksOn = false),
            MazeSweeper.TimedBlade.dive(eastward, tile(2969, 5016)),
        )
        assertEquals(
            Dive(LocAngle.North, tile(2957, 5076), walksOn = false),
            MazeSweeper.TimedBlade.dive(northward, tile(2957, 5074)),
        )
    }

    @Test
    fun `blades in a wall only reach the tiles along it`() {
        val scythe = loc(2970, 5037, LocAngle.East, width = 2, length = 3)
        val saw = loc(3026, 5017, LocAngle.South, width = 2, length = 2)

        assertEquals(
            Dive(LocAngle.North, tile(2971, 5039), walksOn = true),
            MazeSweeper.WallScythe.dive(scythe, tile(2971, 5037)),
        )
        assertNull(MazeSweeper.WallScythe.dive(scythe, tile(2970, 5037)))
        assertEquals(
            Dive(LocAngle.West, tile(3025, 5017), walksOn = false),
            MazeSweeper.WallSaw.dive(saw, tile(3027, 5017)),
        )
        assertNull(MazeSweeper.WallSaw.dive(saw, tile(3027, 5018)))
    }

    @Test
    fun `traps go off on the tile in front of them`() {
        val spikes = loc(2990, 5053, LocAngle.East)
        val northernCrusher = loc(3027, 5034, LocAngle.South, width = 2)
        val southernCrusher = loc(3027, 5032, LocAngle.North, width = 2)
        val floor = loc(3011, 5004, LocAngle.West)

        assertEquals(tile(2991, 5053), MazeTrap.WallSpikes.triggerTile(spikes))
        assertEquals(tile(3027, 5034), MazeTrap.Crusher.triggerTile(northernCrusher))
        assertEquals(tile(3027, 5033), MazeTrap.Crusher.triggerTile(southernCrusher))
        assertEquals(tile(3011, 5004), MazeTrap.FloorSpikes.triggerTile(floor))
    }

    @Test
    fun `spinning blades catch players on every tile around the pedestal`() {
        val blades = loc(2972, 5034, LocAngle.West, width = 3, length = 3)
        assertTrue(MazeTrap.SpinningBlades.catches(blades, tile(2972, 5034)))
        assertTrue(MazeTrap.SpinningBlades.catches(blades, tile(2974, 5036)))
        assertFalse(MazeTrap.SpinningBlades.catches(blades, tile(2975, 5036)))
    }

    private fun loc(x: Int, z: Int, angle: LocAngle, width: Int = 1, length: Int = 1) =
        BoundLocInfo(
            LocInfo(layer = 2, tile(x, z), LocEntity(1, LocShape.CentrepieceStraight.id, angle.id)),
            width,
            length,
            forceApproachFlags = 0,
        )

    private fun tile(x: Int, z: Int) = CoordGrid(x, z, level = 1)

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(243).close()
        }
    }
}

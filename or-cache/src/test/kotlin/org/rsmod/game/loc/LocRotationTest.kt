package org.rsmod.game.loc

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class LocRotationTest {
    @Test
    fun `an offset turns a quarter clockwise per angle`() {
        val east = listOf(1, 0)
        val turned =
            LocAngle.entries.map { angle ->
                val offset = angle.rotate(east[0], east[1])
                listOf(offset.x, offset.z)
            }
        assertEquals(
            listOf(listOf(1, 0), listOf(0, -1), listOf(-1, 0), listOf(0, 1)),
            turned,
        )
    }

    @Test
    fun `unrotate takes every angle back to the modelled offset`() {
        for (angle in LocAngle.entries) {
            for (dx in -2..2) {
                for (dz in -2..2) {
                    val world = angle.rotate(dx, dz)
                    val model = angle.unrotate(world.x, world.z)
                    assertEquals(dx, model.x, "x at $angle from ($dx, $dz)")
                    assertEquals(dz, model.z, "z at $angle from ($dx, $dz)")
                }
            }
        }
    }

    @Test
    fun `rotatePoint matches the offset rotation for a one tile loc`() {
        for (angle in LocAngle.entries) {
            val loc = locInfo(angle, width = 1, length = 1)
            val offset = angle.rotate(2, -1)
            assertEquals(loc.coords.translate(offset.x, offset.z), loc.rotatePoint(2, -1))
        }
    }

    @Test
    fun `rotatePoint walks a multi tile anchor round to its rotated corner`() {
        val loc = locInfo(LocAngle.North, width = 2, length = 3)
        assertEquals(loc.coords.translate(0, 1), loc.rotatePoint(0, 0))
    }

    private fun locInfo(angle: LocAngle, width: Int, length: Int): BoundLocInfo =
        BoundLocInfo(
            coords = CoordGrid(3200, 3200, 0),
            entity = LocEntity(id = 1, shape = 10, angle = angle.id),
            layer = 0,
            width = width,
            length = length,
            forceApproachFlags = 0,
        )
}

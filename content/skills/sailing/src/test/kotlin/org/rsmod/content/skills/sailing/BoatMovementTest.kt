package org.rsmod.content.skills.sailing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BoatMovementTest {
    private val openSea = SailableCheck { _, _, _ -> true }

    private fun raft(tileX: Int = 3200, tileZ: Int = 3200, angle: Int = BoatHeading.NORTH) =
        BoatMotion(
            hull = BoatType.Raft.hull,
            fineX = tileX * 128 + 64,
            fineZ = tileZ * 128 + 64,
            level = 0,
            angle = angle,
        )

    @Test
    fun `headings follow the client's compass`() {
        assertEquals(FineDelta(0, -128), BoatHeading.toFineDelta(BoatHeading.SOUTH, 128))
        assertEquals(FineDelta(-128, 0), BoatHeading.toFineDelta(BoatHeading.WEST, 128))
        assertEquals(FineDelta(0, 128), BoatHeading.toFineDelta(BoatHeading.NORTH, 128))
        assertEquals(FineDelta(128, 0), BoatHeading.toFineDelta(BoatHeading.EAST, 128))
        assertEquals(BoatHeading.NORTH, BoatHeading.fromDelta(0, 10))
        assertEquals(BoatHeading.EAST, BoatHeading.fromDelta(10, 0))
        assertEquals(BoatHeading.WEST, BoatHeading.packedToAngle(4))
    }

    @Test
    fun `angled steps round to quarter tiles like live boats`() {
        assertEquals(FineDelta(-64, 192), BoatHeading.toFineDelta(896, 192))
        assertEquals(FineDelta(-128, 128), BoatHeading.toFineDelta(768, 192))
        assertEquals(FineDelta(-192, 64), BoatHeading.toFineDelta(640, 192))
        assertEquals(FineDelta(-96, -224), BoatHeading.toFineDelta(128, 256))
        assertEquals(FineDelta(-32, 64), BoatHeading.toFineDelta(896, 64))
    }

    @Test
    fun `turns take the clockwise half turn when reversing`() {
        assertEquals(1024, BoatHeading.turnDelta(0, 1024))
        assertEquals(-128, BoatHeading.turnDelta(0, 1920))
        assertEquals(128, BoatHeading.turnDelta(1920, 0))
    }

    @Test
    fun `full sail gathers way by the acceleration up to the hull speed`() {
        val boat = raft()
        boat.moveMode = BoatMoveMode.Full
        val startZ = boat.fineZ
        BoatMovement.tick(boat, openSea)
        assertEquals(64, boat.velocity)
        BoatMovement.tick(boat, openSea)
        BoatMovement.tick(boat, openSea)
        BoatMovement.tick(boat, openSea)
        assertEquals(192, boat.velocity)
        assertEquals(startZ + 64 + 128 + 192 + 192, boat.fineZ)
    }

    @Test
    fun `lowering the sails lets the boat coast to a stop`() {
        val boat = raft()
        boat.moveMode = BoatMoveMode.Full
        repeat(5) { BoatMovement.tick(boat, openSea) }
        boat.moveMode = BoatMoveMode.Stopped
        repeat(2) { BoatMovement.tick(boat, openSea) }
        assertEquals(64, boat.velocity)
        BoatMovement.tick(boat, openSea)
        assertEquals(0, boat.velocity)
    }

    @Test
    fun `the boat turns toward its heading 128 units a tick`() {
        val boat = raft()
        boat.heading = BoatHeading.EAST
        val step = BoatMovement.tick(boat, openSea)
        assertTrue(step.turned)
        assertEquals(BoatHeading.NORTH + 128, boat.angle)
        repeat(3) { BoatMovement.tick(boat, openSea) }
        assertEquals(BoatHeading.EAST, boat.angle)
    }

    @Test
    fun `reverse backs the boat up half a tile a tick`() {
        val boat = raft()
        boat.moveMode = BoatMoveMode.Reverse
        val startZ = boat.fineZ
        BoatMovement.tick(boat, openSea)
        assertEquals(-64, boat.velocity)
        assertEquals(startZ - 64, boat.fineZ)
        assertEquals(BoatHeading.NORTH, boat.angle)
    }

    @Test
    fun `a boat slides along a coast it hits at an angle`() {
        // Land north of z 3205: the boat heading north-east keeps its east-west part.
        val coast = SailableCheck { _, z, _ -> z < 3205 }
        val boat = raft(angle = BoatHeading.NORTH + 256)
        boat.heading = boat.angle
        boat.moveMode = BoatMoveMode.Full
        var slid = false
        repeat(12) { slid = BoatMovement.tick(boat, coast).slid || slid }
        assertTrue(slid)
        assertTrue(boat.velocity > 0)
        val tiles = BoatMovement.hullTiles(boat.hull, boat.fineX, boat.fineZ, boat.angle)
        assertTrue(tiles.all { BoatMovement.unpackZ(it) < 3205 })
    }

    @Test
    fun `a boat runs aground head on and loses its way`() {
        val wall = SailableCheck { _, z, _ -> z < 3205 }
        val boat = raft()
        boat.moveMode = BoatMoveMode.Full
        var blocked = false
        repeat(10) { blocked = BoatMovement.tick(boat, wall).blocked || blocked }
        assertTrue(blocked)
        val tiles = BoatMovement.hullTiles(boat.hull, boat.fineX, boat.fineZ, boat.angle)
        assertTrue(tiles.all { BoatMovement.unpackZ(it) < 3205 })
    }

    @Test
    fun `the raft's hull covers one tile across and three along`() {
        val boat = raft()
        val tiles = BoatMovement.hullTiles(boat.hull, boat.fineX, boat.fineZ, boat.angle)
        val xs = tiles.map(BoatMovement::unpackX).toSet()
        val zs = tiles.map(BoatMovement::unpackZ).toSet()
        assertEquals(setOf(3200), xs)
        assertEquals(setOf(3199, 3200, 3201), zs)
        val onlyColumn = SailableCheck { x, _, _ -> x == 3200 }
        assertFalse(BoatMovement.canOccupy(boat, boat.fineX + 256, boat.fineZ, boat.angle, onlyColumn))
    }
}

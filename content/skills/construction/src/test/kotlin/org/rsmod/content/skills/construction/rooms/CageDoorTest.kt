package org.rsmod.content.skills.construction.rooms

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

class CageDoorTest {
    @Test
    fun `only those outside the cage are turned away, whichever way the room is turned`() {
        val door = CoordGrid(1971, 5725)
        for (angle in LocAngle.entries) {
            val exit = DoorTranslations.translateOpen(door, LocShape.WallStraight, angle)
            val outwardX = exit.x - door.x
            val outwardZ = exit.z - door.z
            for (aside in -1..1) {
                val inside = door.translate(aside * outwardZ, aside * outwardX)
                val outside = exit.translate(aside * outwardZ, aside * outwardX)
                assertTrue(CageDoorActions.isBehind(door, exit, inside)) { "$angle $inside" }
                assertFalse(CageDoorActions.isBehind(door, exit, outside)) { "$angle $outside" }
            }
        }
    }
}

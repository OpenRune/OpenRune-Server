package org.rsmod.api.analytics

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjEntity
import org.rsmod.game.obj.ObjScope
import org.rsmod.map.CoordGrid

class GroundSpawnTrackingTest {
    @Test
    fun `skips map boot and respawn ground items`() {
        val obj = ground(ObjScope.Perm, Obj.NULL_OBSERVER_ID)
        assertFalse(GroundSpawnTracking.recordSpawn(obj))
        assertFalse(GroundSpawnTracking.recordRemove(obj, "DESPAWNED"))
        assertTrue(GroundSpawnTracking.recordRemove(obj, "GROUND_PICKUP"))
    }

    @Test
    fun `skips unowned server ground spawns`() {
        val obj = ground(ObjScope.Temp, Obj.NULL_OBSERVER_ID)
        assertFalse(GroundSpawnTracking.recordSpawn(obj))
        assertFalse(GroundSpawnTracking.recordRemove(obj, "DESPAWNED"))
        assertTrue(GroundSpawnTracking.recordRemove(obj, "GROUND_PICKUP"))
    }

    @Test
    fun `records owned player and npc ground drops`() {
        val obj = ground(ObjScope.Private, ownerId = 42L)
        assertTrue(GroundSpawnTracking.recordSpawn(obj))
        assertTrue(GroundSpawnTracking.recordRemove(obj, "DESPAWNED"))
        assertTrue(GroundSpawnTracking.recordRemove(obj, "GROUND_PICKUP"))
    }

    private fun ground(scope: ObjScope, ownerId: Long): Obj =
        Obj(
            coords = CoordGrid(3200, 3200, 0),
            entity = ObjEntity(995, 1, scope.id),
            creationCycle = 0,
            receiverId = ownerId,
            ownerId = ownerId,
        )
}

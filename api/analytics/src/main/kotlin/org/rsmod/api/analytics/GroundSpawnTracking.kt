package org.rsmod.api.analytics

import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjScope

internal object GroundSpawnTracking {
    fun recordSpawn(obj: Obj): Boolean =
        obj.scope != ObjScope.Perm && obj.ownerId != Obj.NULL_OBSERVER_ID

    fun recordRemove(obj: Obj, reason: String): Boolean =
        reason == "GROUND_PICKUP" || recordSpawn(obj)
}

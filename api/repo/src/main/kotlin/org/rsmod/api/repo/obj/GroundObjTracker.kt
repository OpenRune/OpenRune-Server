package org.rsmod.api.repo.obj

import org.rsmod.game.obj.Obj

public interface GroundObjListener {
    public fun onSpawn(obj: Obj)

    public fun onRemove(obj: Obj, reason: String)
}

public object GroundObjTracker {
    @Volatile
    public var listener: GroundObjListener? = null

    public fun spawned(obj: Obj) {
        listener?.onSpawn(obj)
    }

    public fun removed(obj: Obj, reason: String) {
        listener?.onRemove(obj, reason)
    }
}

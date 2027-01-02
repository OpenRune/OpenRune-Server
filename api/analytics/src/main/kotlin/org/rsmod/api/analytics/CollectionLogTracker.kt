package org.rsmod.api.analytics

import org.rsmod.game.entity.Player

public fun interface CollectionLogListener {
    public fun onUnlock(player: Player, itemId: Int, count: Int)
}

public object CollectionLogTracker {
    @Volatile
    public var listener: CollectionLogListener? = null

    public fun unlocked(player: Player, itemId: Int, count: Int) {
        listener?.onUnlock(player, itemId, count)
    }
}

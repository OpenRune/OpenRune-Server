package org.rsmod.api.inv.storage

import org.rsmod.game.entity.Player

public fun interface VirtualStorageMutationListener {
    public fun onMoved(player: Player, store: String, itemId: Int, delta: Int)
}

public object VirtualStorageTracking {
    @Volatile public var listener: VirtualStorageMutationListener? = null

    private val suppressDepth: ThreadLocal<Int> = ThreadLocal.withInitial { 0 }

    public val storeTrackingSuppressed: Boolean
        get() = suppressDepth.get() > 0

    public fun moved(player: Player, store: String, itemId: Int, delta: Int) {
        if (delta == 0) {
            return
        }
        listener?.onMoved(player, store, itemId, delta)
    }

    public fun <T> withoutStoreTracking(action: () -> T): T {
        suppressDepth.set(suppressDepth.get() + 1)
        try {
            return action()
        } finally {
            suppressDepth.set(suppressDepth.get() - 1)
        }
    }
}

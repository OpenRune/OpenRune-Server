package org.rsmod.api.analytics

import org.rsmod.api.inv.storage.VirtualStorageMutationListener
import org.rsmod.api.inv.storage.VirtualStorageTracking
import org.rsmod.game.entity.Player

public fun interface VirtualStorageListener {
    public fun onMoved(
        player: Player,
        store: String,
        itemId: Int,
        delta: Int,
    )
}

public object VirtualStorageTracker {
    @Volatile
    public var listener: VirtualStorageListener? = null
        set(value) {
            field = value
            VirtualStorageTracking.listener =
                if (value == null) {
                    null
                } else {
                    VirtualStorageMutationListener { player, store, itemId, delta ->
                        value.onMoved(player, store, itemId, delta)
                    }
                }
        }

    public fun containerId(characterId: Int, store: String): String = "virt:$characterId:$store"

    public fun moved(player: Player, store: String, itemId: Int, delta: Int) {
        if (delta == 0 || VirtualStorageTracking.storeTrackingSuppressed) {
            return
        }
        VirtualStorageTracking.moved(player, store, itemId, delta)
    }
}

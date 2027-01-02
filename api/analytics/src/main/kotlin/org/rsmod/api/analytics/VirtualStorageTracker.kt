package org.rsmod.api.analytics

import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.VirtualStorageMutationListener
import org.rsmod.api.inv.storage.VirtualStorageTracking
import org.rsmod.game.entity.Player

public fun interface VirtualStorageListener {
    public fun onMoved(
        player: Player,
        store: String,
        itemId: Int,
        delta: Int,
        actionId: Long,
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
                    VirtualStorageMutationListener { player, store, itemId, delta, actionId ->
                        value.onMoved(player, store, itemId, delta, actionId)
                    }
                }
        }

    public fun containerId(worldType: String, characterId: Int, store: String): String =
        "virt:$worldType:$characterId:$store"

    public fun register(storage: VirtualStorage) {
        VirtualStorageTracking.register(storage)
    }

    public fun discover() {
        VirtualStorageTracking.discover()
    }

    public fun snapshot(player: Player): Map<String, Map<Int, Int>> =
        VirtualStorageTracking.snapshot(player)

    public fun capture(player: Player) {
        VirtualStorageTracking.capture(player)
    }

    public fun diff(player: Player) {
        VirtualStorageTracking.diff(player)
    }

    public fun flushDirty(player: Player) {
        VirtualStorageTracking.flushDirty(player)
    }

    public fun forget(characterId: Int) {
        VirtualStorageTracking.forget(characterId)
    }
}

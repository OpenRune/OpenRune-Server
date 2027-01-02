package org.rsmod.api.inv.storage

import org.rsmod.game.entity.Player

/**
 * A varbit/attr item store. Object and enum stores are discovered at boot. [storeName] defaults to
 * the class name in snake_case (`FishBarrel` → `fish_barrel`). Override [storeName] when one class
 * backs several stores.
 */
public interface VirtualStorage {
    public val storeName: String
        get() = virtualStorageName(this)

    public fun snapshot(player: Player): Map<Int, Int>
}

/**
 * Runs a store mutation and records the quantity change immediately. Var writes that skip this
 * helper are recorded after the current player actions, and the end-of-cycle snapshot still
 * catches anything left.
 */
public fun <T> VirtualStorage.mutate(player: Player, action: () -> T): T =
    VirtualStorageTracking.mutate(player, action)

public fun virtualStorageName(storage: Any): String {
    val simple = storage::class.simpleName ?: storage.javaClass.simpleName
    return buildString(simple.length + 4) {
        for ((index, ch) in simple.withIndex()) {
            if (ch.isUpperCase() && index > 0) {
                append('_')
            }
            append(ch.lowercaseChar())
        }
    }
}

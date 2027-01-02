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

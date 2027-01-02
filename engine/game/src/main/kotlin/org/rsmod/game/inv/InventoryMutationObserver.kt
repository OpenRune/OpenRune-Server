package org.rsmod.game.inv

import org.rsmod.game.entity.Player

public interface InventoryMutationObserver {
    public fun onCleared(player: Player, inventory: Inventory, removed: List<InvObj>)

    public fun onVarsChanged(
        player: Player,
        inventory: Inventory,
        obj: InvObj,
        previousVars: Int,
    ) {}
}

public object InventoryMutationObserverHolder {
    @Volatile public var instance: InventoryMutationObserver? = null

    private val suppressDepth: ThreadLocal<Int> = ThreadLocal.withInitial { 0 }

    public val suppressed: Boolean
        get() = suppressDepth.get() > 0

    public fun <T> withoutObservation(action: () -> T): T {
        suppressDepth.set(suppressDepth.get() + 1)
        try {
            return action()
        } finally {
            suppressDepth.set(suppressDepth.get() - 1)
        }
    }
}

package org.rsmod.game.entity

public fun interface PlayerVarMutationObserver {
    public fun onChanged(player: Player)
}

public object PlayerVarMutationObserverHolder {
    @Volatile public var instance: PlayerVarMutationObserver? = null

    public fun notify(player: Player) {
        instance?.onChanged(player)
    }
}

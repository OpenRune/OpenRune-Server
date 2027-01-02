package org.rsmod.api.death

import org.rsmod.game.entity.Player

public fun interface PlayerDeathListener {
    public fun onDeath(player: Player, x: Int, z: Int, plane: Int, pvp: Boolean)
}

public object PlayerDeathTracker {
    @Volatile
    public var listener: PlayerDeathListener? = null

    public fun death(player: Player, x: Int, z: Int, plane: Int, pvp: Boolean) {
        listener?.onDeath(player, x, z, plane, pvp)
    }
}

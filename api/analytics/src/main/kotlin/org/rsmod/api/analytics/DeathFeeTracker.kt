package org.rsmod.api.analytics

import org.rsmod.game.entity.Player

public fun interface DeathFeeListener {
    public fun onFee(player: Player, fee: Int, source: String, place: String)
}

public object DeathFeeTracker {
    @Volatile
    public var listener: DeathFeeListener? = null

    public fun paid(player: Player, fee: Int, source: String, place: String) {
        if (fee <= 0) {
            return
        }
        listener?.onFee(player, fee, source, place)
    }
}

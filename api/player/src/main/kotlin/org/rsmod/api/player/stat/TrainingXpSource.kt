package org.rsmod.api.player.stat

import org.rsmod.game.entity.Player

public fun interface TrainingXpListener {
    public fun onSource(player: Player, source: String)
}

public object TrainingXpSource {
    @Volatile
    public var listener: TrainingXpListener? = null

    public fun note(player: Player, source: String) {
        listener?.onSource(player, source)
    }
}

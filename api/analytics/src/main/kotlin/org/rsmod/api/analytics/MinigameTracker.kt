package org.rsmod.api.analytics

import org.rsmod.game.entity.Player

public fun interface MinigameListener {
    public fun onComplete(player: Player, activity: String, mode: String, durationTicks: Int)
}

public object MinigameTracker {
    @Volatile
    public var listener: MinigameListener? = null

    public fun completed(
        player: Player,
        activity: String,
        mode: String = "normal",
        durationTicks: Int = 0,
    ) {
        listener?.onComplete(player, activity, mode, durationTicks)
    }
}

package org.rsmod.api.analytics

import org.rsmod.game.entity.Player

public fun interface SlayerTaskListener {
    public fun onTask(
        player: Player,
        action: String,
        taskId: Int,
        amount: Int,
        masterId: Int,
        extended: Int,
    )
}

public object SlayerTaskTracker {
    @Volatile
    public var listener: SlayerTaskListener? = null

    public fun changed(
        player: Player,
        action: String,
        taskId: Int,
        amount: Int,
        masterId: Int,
        extended: Int = 0,
    ) {
        listener?.onTask(player, action, taskId, amount, masterId, extended)
    }
}

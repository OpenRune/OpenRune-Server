package org.rsmod.api.analytics

import org.rsmod.game.entity.Player

public fun interface QuestProgressListener {
    public fun onProgress(player: Player, questKey: String, stage: Int, completed: Boolean)
}

public object QuestProgressTracker {
    @Volatile
    public var listener: QuestProgressListener? = null

    public fun progress(player: Player, questKey: String, stage: Int, completed: Boolean) {
        listener?.onProgress(player, questKey, stage, completed)
    }
}

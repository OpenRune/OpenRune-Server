package org.rsmod.api.analytics

import org.rsmod.game.entity.Player

public fun interface ClueTrailListener {
    public fun onClue(player: Player, eventType: String, difficulty: Int, completed: Int)
}

public object ClueTrailTracker {
    @Volatile
    public var listener: ClueTrailListener? = null

    public fun opened(player: Player, difficulty: Int) {
        listener?.onClue(player, "CLUE_OPEN", difficulty, 0)
    }

    public fun completed(player: Player, difficulty: Int, completed: Int) {
        listener?.onClue(player, "CLUE_COMPLETE", difficulty, completed)
    }
}

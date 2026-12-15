package org.rsmod.content.raids.tob.raid

import jakarta.inject.Inject
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.game.entity.Player

class TobRetrievalDeathHook @Inject constructor() : PlayerDeathCleanupHook {
    override fun cleanup(player: Player) {
        TobRetrieval.discard(player)
    }
}

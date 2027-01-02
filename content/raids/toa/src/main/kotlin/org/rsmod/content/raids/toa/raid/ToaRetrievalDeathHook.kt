package org.rsmod.content.raids.toa.raid

import jakarta.inject.Inject
import org.rsmod.api.death.PlayerDeathRetrievalHook
import org.rsmod.game.entity.Player

class ToaRetrievalDeathHook @Inject constructor() : PlayerDeathRetrievalHook {
    override fun cleanup(player: Player) {
        ToaRetrieval.discard(player)
    }
}

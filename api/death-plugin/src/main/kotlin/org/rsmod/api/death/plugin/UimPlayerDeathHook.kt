package org.rsmod.api.death.plugin

import jakarta.inject.Inject
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_PVP
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_PVP_EXTERNAL
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_STANDARD
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.UntradeableHandling

public class UimPlayerDeathHook @Inject constructor() : PlayerDeathHook {
    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        if (!context.isUIM) return null
        return if (context.isPvpDeath) pvpDeath(context) else privatePile(context)
    }

    private fun privatePile(context: PlayerDeathContext): PlayerDeathHandling =
        PlayerDeathHandling(
            keepCount = 0,
            dropReceiver = context.player,
            dropDuration = DROP_DURATION_STANDARD,
            revealDelay = NEVER_PUBLIC,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
        )

    private fun pvpDeath(context: PlayerDeathContext): PlayerDeathHandling =
        PlayerDeathHandling(
            keepCount = 0,
            dropReceiver = context.killer,
            dropDuration =
                if (context.inWilderness) DROP_DURATION_PVP else DROP_DURATION_PVP_EXTERNAL,
            revealDelay = if (context.killer != null) PVP_REVEAL_DELAY else 0,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
        )

    private companion object {
        private const val NEVER_PUBLIC = Int.MAX_VALUE
    }
}

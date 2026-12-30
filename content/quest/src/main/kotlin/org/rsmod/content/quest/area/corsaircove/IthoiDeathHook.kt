package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_STANDARD
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathDrops.Companion.standardKeepCount
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.UntradeableHandling

/** Moves lost items down to the beach, since the player's copy of the hut goes with them. */
class IthoiDeathHook @Inject constructor(private val scenes: CurseScenes) : PlayerDeathHook {
    override val priority: Int = 10

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        val player = context.player
        if (scenes[player] == null) {
            return null
        }
        return PlayerDeathHandling(
            keepCount = standardKeepCount(context.hasProtectItem),
            dropReceiver = player,
            dropDuration = DROP_DURATION_STANDARD,
            revealDelay = if (context.isUIM) Int.MAX_VALUE else PVP_REVEAL_DELAY,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
            grave = DeathGrave(coords = HutRamp.BOTTOM).takeUnless { context.isUIM },
            dropCoords = HutRamp.BOTTOM,
        )
    }
}

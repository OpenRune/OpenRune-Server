package org.rsmod.content.quest.area.morytania.priestinperil

import jakarta.inject.Inject
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_PVP_EXTERNAL
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_STANDARD
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathDrops.Companion.standardKeepCount
import org.rsmod.api.death.PlayerDeathDrops.Companion.wildernessKeepCount
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.UntradeableHandling

/** Moves lost items out of the guardian's chamber, which is destroyed once the player leaves it. */
class PriestInPerilDeathHook @Inject constructor(private val travel: PriestInPerilTravel) :
    PlayerDeathHook {
    override val priority: Int = 10

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        val player = context.player
        if (!travel.isGuardianInstance(player)) return null
        val pvp = context.isPvpDeath
        return PlayerDeathHandling(
            keepCount =
                if (pvp) wildernessKeepCount(context.isSkulled, context.hasProtectItem)
                else standardKeepCount(context.hasProtectItem),
            dropReceiver =
                when {
                    context.isUIM -> null
                    pvp -> context.killer ?: player
                    else -> player
                },
            dropDuration = if (pvp) DROP_DURATION_PVP_EXTERNAL else DROP_DURATION_STANDARD,
            revealDelay = if (context.isUIM) 0 else PVP_REVEAL_DELAY,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
            grave =
                DeathGrave(coords = PriestInPerilTravel.SURFACE_ENTRY)
                    .takeUnless { pvp || context.isUIM },
            dropCoords = PriestInPerilTravel.SURFACE_ENTRY,
        )
    }
}

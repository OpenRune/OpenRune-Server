package org.rsmod.api.death.plugin

import jakarta.inject.Inject
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_PVP
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_PVP_EXTERNAL
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathDrops.Companion.ultimateIronmanPile
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.instances.InstanceManager
import org.rsmod.map.CoordGrid

public class UimPlayerDeathHook @Inject constructor(private val instances: InstanceManager) :
    PlayerDeathHook {
    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        if (!context.isUIM) return null
        val dropCoords = outsideInstance(context)
        return if (context.isPvpDeath) {
            pvpDeath(context, dropCoords)
        } else {
            ultimateIronmanPile(context.player, dropCoords)
        }
    }

    private fun outsideInstance(context: PlayerDeathContext): CoordGrid? =
        if (context.inInstance) instances.exitFor(context.player) else null

    private fun pvpDeath(context: PlayerDeathContext, dropCoords: CoordGrid?): PlayerDeathHandling =
        PlayerDeathHandling(
            keepCount = 0,
            dropReceiver = context.killer,
            dropDuration =
                if (context.inWilderness) DROP_DURATION_PVP else DROP_DURATION_PVP_EXTERNAL,
            revealDelay = if (context.killer != null) PVP_REVEAL_DELAY else 0,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.DROP,
            dropCoords = dropCoords,
        )
}

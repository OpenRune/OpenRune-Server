package org.rsmod.content.bosses.vardorvis

import jakarta.inject.Inject
import org.rsmod.api.death.DeathGrave
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops.Companion.DROP_DURATION_STANDARD
import org.rsmod.api.death.PlayerDeathDrops.Companion.PVP_REVEAL_DELAY
import org.rsmod.api.death.PlayerDeathDrops.Companion.standardKeepCount
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.instances.InstanceManager

public class VardorvisDeathHook @Inject constructor(private val instances: InstanceManager) :
    PlayerDeathHook {
    override val priority: Int = 10

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        // The shared hook already puts an ultimate ironman's pile at the exit.
        if (context.isUIM) return null
        val player = context.player
        if (instances.sessionForPlayer(player)?.key != VardorvisInstance.KEY) return null
        val outside = instances.exitFor(player) ?: return null
        return PlayerDeathHandling(
            keepCount = standardKeepCount(context.hasProtectItem),
            dropReceiver = player,
            dropDuration = DROP_DURATION_STANDARD,
            revealDelay = PVP_REVEAL_DELAY,
            supplyPile = player.vars["varbit.gravestone_supplypiles_disabled"] == 0,
            untradeableHandling = UntradeableHandling.DROP,
            grave = DeathGrave(coords = outside),
        )
    }
}

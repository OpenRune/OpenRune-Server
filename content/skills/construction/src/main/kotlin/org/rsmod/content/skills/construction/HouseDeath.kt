package org.rsmod.content.skills.construction

import jakarta.inject.Inject
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

internal class HouseDeathHook @Inject constructor(private val pohInstance: PohInstance) :
    PlayerDeathHook {
    override val priority: Int = 50

    override fun handleDeath(context: PlayerDeathContext): PlayerDeathHandling? {
        if (!pohInstance.isInHouse(context.player)) return null
        return PlayerDeathHandling(
            keepCount = Int.MAX_VALUE,
            dropReceiver = null,
            dropDuration = 0,
            revealDelay = 0,
            supplyPile = false,
            untradeableHandling = UntradeableHandling.KEEP,
            safe = true,
        )
    }
}

internal class HouseRespawnHook @Inject constructor(private val pohInstance: PohInstance) :
    PlayerRespawnHook {
    override fun respawnCoords(player: Player): CoordGrid? =
        if (pohInstance.isInHouse(player)) pohInstance.entryCoords(player) else null
}

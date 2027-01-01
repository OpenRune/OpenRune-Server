package org.rsmod.content.slayer

import jakarta.inject.Inject
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class KrystiliaRespawnHook @Inject constructor() : PlayerRespawnHook {
    override val isFallback = true
    override val landingXRadius = 1

    override fun respawnCoords(player: Player): CoordGrid? =
        EDGEVILLE.takeIf { player.slayerKrystiliaEdgevilleSpawnActive }

    private companion object {
        val EDGEVILLE = CoordGrid(3094, 3470)
    }
}

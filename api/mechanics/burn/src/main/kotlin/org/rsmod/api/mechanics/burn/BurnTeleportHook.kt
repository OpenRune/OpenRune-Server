package org.rsmod.api.mechanics.burn

import jakarta.inject.Inject
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.utils.map.BuildAreaUtils
import org.rsmod.game.entity.Player

/** Live sends the burn entry again on a teleport, but not on ladders and other short hops. */
internal class BurnTeleportHook @Inject constructor(private val burn: Burn) : PlayerPostTickHook {
    override fun onPostTick(player: Player) {
        if (player.pendingTelejump && player.leftScene()) {
            player.afterInventoryUpdates { burn.refreshBuff(player) }
        }
    }

    private fun Player.leftScene(): Boolean =
        BuildAreaUtils.isOutsideOfBuildArea(previousCoords, buildArea)
}

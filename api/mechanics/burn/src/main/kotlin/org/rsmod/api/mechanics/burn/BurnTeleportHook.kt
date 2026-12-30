package org.rsmod.api.mechanics.burn

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.utils.map.BuildAreaUtils
import org.rsmod.game.entity.Player

/** Live sends the burn entry again on a teleport, but not on ladders and other short hops. */
internal class BurnTeleportHook @Inject constructor() : PlayerPostTickHook {
    override fun onPostTick(player: Player) {
        if (player.pendingTelejump && player.leftScene()) {
            player.afterInventoryUpdates { player.runClientScript(BUFF_BAR_START, BURN_BUFF, 0) }
        }
    }

    private fun Player.leftScene(): Boolean =
        BuildAreaUtils.isOutsideOfBuildArea(previousCoords, buildArea)

    private companion object {
        private val BURN_BUFF = "struct.buff_burn".asRSCM(RSCMType.STRUCT)
        private val BUFF_BAR_START =
            "clientscript.[clientscript,buff_bar_start]".asRSCM(RSCMType.CLIENTSCRIPT)
    }
}

package org.rsmod.content.bosses.grotesqueguardians

import dev.openrune.ServerCacheManager
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.game.entity.Player

internal object GuardiansTask {
    private const val DUSK = "npc.gargboss_dusk_phase1_defensive"

    fun isAssigned(player: Player): Boolean {
        val dusk = ServerCacheManager.getNpc(DUSK) ?: return false
        return player.vars["varp.slayer_count"] > 0 &&
            SlayerTaskCredit.counts(dusk, SlayerTaskCredit.taskKey(player))
    }
}

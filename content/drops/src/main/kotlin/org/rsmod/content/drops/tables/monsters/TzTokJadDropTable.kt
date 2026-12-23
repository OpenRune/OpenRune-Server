package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.content.slayer.core.SlayerTaskManager
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val tzTokJadDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "TzTok-Jad Drops",
        npcs = npcs("npc.tzhaar_fightcave_swarm_boss"),
        tertiaries =
            rsPlayerTertiaryTable {
                1 outOf 100 weight "obj.jad_pet" count 1 killCondition { player, npc, _ ->
                    player.isOnJadTask(npc)
                }
                1 outOf 200 weight "obj.jad_pet" count 1 killCondition { player, npc, _ ->
                    !player.isOnJadTask(npc)
                }
            },
    )

private fun Player.isOnJadTask(npc: Npc): Boolean =
    vars["varp.slayer_count"] > 0 &&
        SlayerTaskManager.isTaskNpc(npc, SlayerTaskCredit.taskKey(this))

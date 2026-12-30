package org.rsmod.content.drops

import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.content.slayer.core.SlayerTaskManager
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

public fun Player.isOnTaskFor(npc: Npc): Boolean =
    vars["varp.slayer_count"] > 0 &&
        SlayerTaskManager.isTaskNpc(npc, SlayerTaskCredit.taskKey(this))

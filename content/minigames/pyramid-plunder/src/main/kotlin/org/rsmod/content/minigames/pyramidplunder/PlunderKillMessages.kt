package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes

internal class PlunderKillMessages : NpcDeathKillHook {
    override fun onKill(context: NpcDeathKillContext) {
        val type = context.npc.type
        val message =
            when {
                type.isType(PlunderMonsters.SCARAB_SWARM) -> "The scarabs scuttle away."
                PlunderMonsters.MUMMIES.any(type::isType) ->
                    "The mummy you're fighting vanishes in a cloud of smoke."
                else -> return
            }
        context.hero.mes(message, ChatType.Spam)
    }
}

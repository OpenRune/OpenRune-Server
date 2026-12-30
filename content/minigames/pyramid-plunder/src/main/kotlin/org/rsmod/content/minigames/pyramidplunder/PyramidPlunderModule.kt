package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.plugin.module.PluginModule

class PyramidPlunderModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackHook>(ScarabSwarmPoison::class.java)
        addSetBinding<NpcDeathKillHook>(PlunderKillMessages::class.java)
    }
}

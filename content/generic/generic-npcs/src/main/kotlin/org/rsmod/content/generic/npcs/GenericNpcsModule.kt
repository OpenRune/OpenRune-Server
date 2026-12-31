package org.rsmod.content.generic.npcs

import org.rsmod.api.npc.aggression.AggressionTolerance
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.plugin.module.PluginModule

class GenericNpcsModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerPostTickHook>(AggressionTolerance::class.java)
    }
}

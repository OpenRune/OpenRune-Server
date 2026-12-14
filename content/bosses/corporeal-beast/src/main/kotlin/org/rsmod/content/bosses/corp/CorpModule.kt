package org.rsmod.content.bosses.corp

import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.plugin.module.PluginModule

class CorpModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcDeathDropHook>(CorpCoreDropHook::class.java)
        addSetBinding<NpcDeathDropHook>(CorpIronmanLootHook::class.java)
        addSetBinding<PlayerPostTickHook>(CorpLair::class.java)
    }
}

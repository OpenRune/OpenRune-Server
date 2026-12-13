package org.rsmod.content.bosses.corp

import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.plugin.module.PluginModule

class CorpModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcDeathDropHook>(CorpCoreDropHook::class.java)
    }
}

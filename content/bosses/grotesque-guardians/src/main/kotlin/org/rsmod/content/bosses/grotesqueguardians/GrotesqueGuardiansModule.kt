package org.rsmod.content.bosses.grotesqueguardians

import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.plugin.module.PluginModule

internal class GrotesqueGuardiansModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerDeathHook>(RoofDeathHook::class.java)
        addSetBinding<PlayerDeathPreDropHook>(MagicalChestRetrieval::class.java)
        addSetBinding<RetrievalService>(MagicalChestRetrieval::class.java)
    }
}

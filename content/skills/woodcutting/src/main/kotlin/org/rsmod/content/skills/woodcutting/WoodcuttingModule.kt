package org.rsmod.content.skills.woodcutting

import org.rsmod.api.inv.storage.PlayerItemStorageHook
import org.rsmod.api.stats.levelmod.InvisibleLevelMod
import org.rsmod.content.skills.woodcutting.forestry.ForestryKitStorageHook
import org.rsmod.plugin.module.PluginModule

class WoodcuttingModule : PluginModule() {
    override fun bind() {
        addSetBinding<InvisibleLevelMod>(WoodcuttingLevelBoosts::class.java)
        addSetBinding<PlayerItemStorageHook>(ForestryKitStorageHook::class.java)
    }
}

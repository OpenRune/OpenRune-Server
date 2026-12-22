package org.rsmod.content.skills.woodcutting

import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.stats.levelmod.InvisibleLevelMod
import org.rsmod.content.skills.woodcutting.scripts.EntTrunks
import org.rsmod.plugin.module.PluginModule

class WoodcuttingModule : PluginModule() {
    override fun bind() {
        addSetBinding<InvisibleLevelMod>(WoodcuttingLevelBoosts::class.java)
        addSetBinding<NpcDeathKillHook>(EntTrunks::class.java)
    }
}

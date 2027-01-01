package org.rsmod.content.skills.construction

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.content.skills.construction.games.AttackStoneHook
import org.rsmod.plugin.module.PluginModule

class ConstructionModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(AttackStoneHook::class.java)
    }
}

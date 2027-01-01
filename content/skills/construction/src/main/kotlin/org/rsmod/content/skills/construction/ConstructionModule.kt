package org.rsmod.content.skills.construction

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.content.skills.construction.games.AttackStoneHook
import org.rsmod.plugin.module.PluginModule

class ConstructionModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(AttackStoneHook::class.java)
        addSetBinding<PlayerDeathHook>(HouseDeathHook::class.java)
        addSetBinding<PlayerRespawnHook>(HouseRespawnHook::class.java)
    }
}

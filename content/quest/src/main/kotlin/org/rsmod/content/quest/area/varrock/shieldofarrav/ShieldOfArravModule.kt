package org.rsmod.content.quest.area.varrock.shieldofarrav

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.plugin.module.PluginModule

class ShieldOfArravModule : PluginModule() {
    override fun bind() {
        bindInstance<ShieldOfArravQuest>()
        addSetBinding<NpcAttackValidateHook>(JonnyTheBeardAttackHook::class.java)
        addSetBinding<NpcDeathKillHook>(JonnyTheBeardKillHook::class.java)
        addSetBinding<NpcDeathKillHook>(WeaponsmasterKillHook::class.java)
    }
}

package org.rsmod.content.other.chompy

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.plugin.module.PluginModule

class ChompyHuntingModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(ChompyAttackHook::class.java)
        addSetBinding<NpcDeathKillHook>(ChompyKillHook::class.java)
    }
}

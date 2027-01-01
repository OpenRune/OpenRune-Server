package org.rsmod.content.skills.hunter

import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.plugin.module.PluginModule

class HunterModule : PluginModule() {
    override fun bind() {
        addSetBinding<HeldEquipValidateHook>(FalconerGloveEquipHook::class.java)
    }
}

package org.rsmod.content.skills.crafting

import org.rsmod.api.player.hook.FurnaceSmeltHook
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.content.skills.crafting.rings.AncientRingEquipHook
import org.rsmod.content.skills.crafting.rings.AncientRingSmeltHook
import org.rsmod.plugin.module.PluginModule

class CraftingModule : PluginModule() {
    override fun bind() {
        addSetBinding<FurnaceSmeltHook>(AncientRingSmeltHook::class.java)
        addSetBinding<HeldEquipValidateHook>(AncientRingEquipHook::class.java)
    }
}

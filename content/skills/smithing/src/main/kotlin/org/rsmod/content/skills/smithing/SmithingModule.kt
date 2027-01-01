package org.rsmod.content.skills.smithing

import org.rsmod.api.inv.storage.PlayerItemStorageHook
import org.rsmod.api.player.hook.AnvilOpHook
import org.rsmod.api.player.hook.FurnaceSmeltHook
import org.rsmod.content.skills.smithing.coalbag.CoalBagStorageHook
import org.rsmod.plugin.module.PluginModule

public class SmithingModule : PluginModule() {
    override fun bind() {
        newSetBinding<SmithingRestrictHook>()
        addSetBinding<PlayerItemStorageHook>(CoalBagStorageHook::class.java)
        newSetBinding<FurnaceSmeltHook>()
        newSetBinding<AnvilOpHook>()
    }
}

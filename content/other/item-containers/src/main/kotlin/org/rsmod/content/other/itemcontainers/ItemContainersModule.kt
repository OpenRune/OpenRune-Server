package org.rsmod.content.other.itemcontainers

import org.rsmod.api.inv.storage.PlayerItemStorageHook
import org.rsmod.plugin.module.PluginModule

class ItemContainersModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerItemStorageHook>(ItemContainerStorageHook::class.java)
    }
}

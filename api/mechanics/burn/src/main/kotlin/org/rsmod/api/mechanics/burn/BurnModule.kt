package org.rsmod.api.mechanics.burn

import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.plugin.module.PluginModule

internal class BurnModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerPostTickHook>(BurnTeleportHook::class.java)
    }
}

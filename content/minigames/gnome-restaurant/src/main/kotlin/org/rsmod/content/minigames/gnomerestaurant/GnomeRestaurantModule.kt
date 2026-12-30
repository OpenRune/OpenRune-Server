package org.rsmod.content.minigames.gnomerestaurant

import org.rsmod.api.player.hook.PlayerNpcOpHook
import org.rsmod.plugin.module.PluginModule

class GnomeRestaurantModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerNpcOpHook>(CustomerHook::class.java)
    }
}

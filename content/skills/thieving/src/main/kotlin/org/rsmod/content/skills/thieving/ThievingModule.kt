package org.rsmod.content.skills.thieving

import org.rsmod.api.player.hook.PlayerNpcOpHook
import org.rsmod.plugin.module.PluginModule

class ThievingModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerNpcOpHook>(StallOwnerRefusalHook::class.java)
    }
}

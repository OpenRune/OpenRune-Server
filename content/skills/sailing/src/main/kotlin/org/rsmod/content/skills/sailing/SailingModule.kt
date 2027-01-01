package org.rsmod.content.skills.sailing

import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.plugin.module.PluginModule

class SailingModule : PluginModule() {
    override fun bind() {
        addSetBinding<SpadeDigHook>(LostSchematicDig::class.java)
    }
}

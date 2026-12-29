package org.rsmod.content.quest.area.kandarin.dwarfcannon

import org.rsmod.api.player.hook.PlayerLocOpHook
import org.rsmod.plugin.module.PluginModule

class DwarfCannonModule : PluginModule() {
    override fun bind() {
        bindInstance<DwarfCannonQuest>()
        bindInstance<DwarfCannonNulodion>()
        addSetBinding<PlayerLocOpHook>(CampCannonHook::class.java)
    }
}

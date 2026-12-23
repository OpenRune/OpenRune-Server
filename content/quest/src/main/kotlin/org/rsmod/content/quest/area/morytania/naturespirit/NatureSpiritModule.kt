package org.rsmod.content.quest.area.morytania.naturespirit

import org.rsmod.api.player.hook.PlayerObjTakeValidateHook
import org.rsmod.plugin.module.PluginModule

class NatureSpiritModule : PluginModule() {
    override fun bind() {
        bindInstance<NatureSpirit>()
        addSetBinding<PlayerObjTakeValidateHook>(FillimanCamp::class.java)
    }
}
